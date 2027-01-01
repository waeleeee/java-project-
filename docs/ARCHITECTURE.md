# Architecture

**Stack:** Java 17 · Jakarta Servlet 6 / JSP 3.1 + JSTL 3 (Tomcat 10.1) · JPA 3.1 via Hibernate 6.5 · PostgreSQL · BCrypt (jbcrypt) · Maven (WAR).
Spring Boot is not used (course requirement: Jakarta EE).

```
Browser → AuthFilter (login + CSRF + headers)
        → Servlet (controller/)  ── checks role (AccessPolicy) ──┐
        → Service (service/)     ── business rules + transaction (Db.tx / Db.read)
        → Repository (repository/) ── JPQL through the thread's EntityManager
        → PostgreSQL
        ← JSP view (WEB-INF/views, only presentation; not reachable directly)
```

| Package | Responsibility |
|---|---|
| `entity`, `enums` | Domain model (JPA entities, `BaseEntity` with created/updated timestamps) |
| `repository` | Persistence only (`AbstractRepository<T>` + specific queries) |
| `service` | Business logic, validation, workflow, notifications, history |
| `controller` | HTTP handling; one servlet per module (`/users/*`, `/equipment/*`, `/requests/*`, `/interventions/*`, `/notifications`, `/reports`, `/technicians`, `/login`, `/logout`, `/dashboard`, `/profile`, `/knowledge/*`, `/diagnosis/*`, `/catalogue/*`) |
| `security` | `AuthFilter`, `AccessPolicy` (server-side role checks), `SecurityService` (BCrypt, session) |
| `config` | `HibernateConfig` (EntityManagerFactory; DB credentials from environment) |
| `knowledge` | Pure calculations of the knowledge module: no database, no HTTP (see KNOWLEDGE_MANAGEMENT.md) |
| `util` | `Db` (unit of work), `RequestWorkflow`, `Dates`, exceptions |

## Key decisions
* **Unit of work (`Db`)**: services open one EntityManager/transaction per use case (`Db.tx`); repositories fetch it with `Db.em()`. Nested calls join the same transaction, so e.g. "complete intervention" updates intervention + request + equipment + history + notifications atomically.
* **Authorization is server-side**: every servlet calls `require(role…)`; services re-check ownership (employee sees own requests, technician only assigned ones). Hiding buttons in JSP is only cosmetic.
* **Security**: BCrypt (cost 12) hashes, session id regenerated at login (anti-fixation), per-session CSRF token on every POST, `HttpOnly` cookie, 30 min timeout, `X-Frame-Options`, output escaped with `<c:out>`, JPQL with bind parameters only, JSPs under `WEB-INF`. Each authenticated request reloads the user's enabled flag and role; disabled accounts are signed out and role changes take effect immediately. Login failures are counted by username/IP pair and trigger a 15-minute lock after five failures in 15 minutes.
* **Concurrency**: requests and interventions use optimistic versions. PostgreSQL also enforces one `ASSIGNED`/`IN_PROGRESS` intervention per request; stale writes and duplicate active assignments are returned as conflicts.
* **Evidence integrity**: what makes a repair count is decided in `knowledge/OutcomeRules` and enforced again by PostgreSQL triggers and composite foreign keys. Scores are calculated on each read, so they can never disagree with the evidence.
* **Schema** is owned by `database/schema.sql`; Hibernate runs with `hbm2ddl.auto=none`.
* ManyToOne associations are `EAGER` because entities are used after the EntityManager is closed (simple, adequate at this scale).

## Languages

* `util/Lang` holds both languages. The English text is the key and `i18n/fr.po` gives the French one, so a missing
  translation shows English instead of breaking a page. `LangTest` fails when a page, a label or a report has no French text.
* `AuthFilter` chooses the language of each request (cookie `maintenix_language`, then `Accept-Language`) and gives the pages
  `tr` (`${tr['Save']}`, `${tr.of('Page {0} of {1}', a, b)}`) and `said` for finished messages. Java uses `Lang.t(...)`.
* Notifications, history and refusals stay in English in the database and are translated when they are read. In `fr.po`,
  `#. message` marks those texts. Two people can therefore read the same notification in different languages.
* Catalogue terms and the demonstration requests are translated through the same file; their edit forms show the recorded text.
