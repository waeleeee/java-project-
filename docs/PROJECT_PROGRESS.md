# Project progress

| Phase | Status |
|---|---|
| 1 Architecture & environment | Done (Jakarta EE 10 / Tomcat 10.1 / PostgreSQL) |
| 2 Foundation (pom, config, DB scripts) | Done |
| 3 Domain & persistence | Done (7 entities, 7 repositories) |
| 4 Authentication & authorization | Done (BCrypt, session, CSRF, role checks in every servlet) |
| 5 Core features | Done (users, equipment, requests, assignment/scheduling, interventions) |
| 6 Dashboard & UI | Done (role-aware dashboard, responsive layout, filters, confirm dialogs) |
| 7 Notifications & reports | Done (auto notifications, 5 reports, technician overview) |
| 8 Testing | Done for this iteration — 34 unit tests pass; full maintenance lifecycle verified with HTTP requests |
| 9 Documentation | Done |
| 10 Final verification | Done for this iteration — build, Tomcat/PostgreSQL startup, lifecycle, history, and permissions verified; see below |

## Verification status (honest)
* **Done:** `mvn package` succeeds with real dependencies; all 34 JUnit tests pass; Tomcat 10.1 and PostgreSQL run locally; the login and administrator pages render; demo logins work; settings persist and the default priority is applied to new requests; duplicate-user validation preserves entered non-password fields; JSPs compile; and an HTTP end-to-end run verified employee request creation, manager approval/assignment, technician start/progress/completion, completion validation, requester notification, equipment status/history, reports, and access/CSRF denials.
* **Still to do:** test the app on another machine/environment. A repeatable PostgreSQL integration-test suite has not been added yet.

## Known limitations / not implemented
* Application settings (organization label, support email, default request priority) are stored in the database; existing databases must apply `database/migrations/V1__application_settings.sql`. Notification deep links require `database/migrations/V2__notification_target_path.sql`.
* Packages are `entity`, `service`, … (no `com.maintenix` prefix).
* Password fields are intentionally cleared after failed submissions; other supported form fields are retained.
* Pagination is available on users, equipment, requests, and interventions. The full PostgreSQL-backed workflow was verified with HTTP requests, but there is not yet a repeatable integration-test suite; see `docs/TESTING.md`.
* `roles` is a reference list; the user's role is stored in the `users.role` column.
* Equipment deletion needs ADMIN and is blocked when requests exist.
* Phase 1 hardening now includes active-work reassignment guards, request-time role/enabled refresh, conditional equipment completion status, optimistic versions and active-assignment uniqueness, username/IP login lockout, and intervention-linked work history. Existing installations must apply migration V4 before deploying this code.
