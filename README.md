# MAINTENIX

Web-based maintenance intervention management system (Java academic project).
Jakarta EE 10 (Servlets + JSP/JSTL) · JPA/Hibernate 6.5 · PostgreSQL · Maven · Tomcat 10.1.

## Quick start

```bash
# 1. database (PostgreSQL 13+)
createdb -U postgres maintenix
psql -U postgres -d maintenix -f database/schema.sql
psql -U postgres -d maintenix -f database/sample-data.sql      # optional demo data
psql -U postgres -d maintenix -f database/sample-knowledge.sql # optional simulated repair knowledge
# for an existing database, apply each new script in database/migrations/
# in numerical order (V1 to V13), after a backup: see docs/INSTALLATION_GUIDE.md

# 2. credentials: environment variables (never committed)
export MAINTENIX_DB_PASSWORD='your-postgres-password'          # Windows PowerShell: $env:MAINTENIX_DB_PASSWORD='...'
# optional: MAINTENIX_DB_URL (default jdbc:postgresql://localhost:5432/maintenix), MAINTENIX_DB_USER (default postgres)

# 3. run (downloads Tomcat 10.1 once via Cargo)
mvn clean package cargo:run
# open http://localhost:8080/maintenix/
```

Alternative: `mvn clean package`, then copy `target/maintenix.war` into the `webapps/` folder of a local **Tomcat 10.1+** (Jakarta namespace; Tomcat 9 will NOT work).

On the computer where the project was prepared, `.\scripts\local.ps1 run` starts a private database and Tomcat from the
Git-ignored `.local` folder (http://127.0.0.1:8090/maintenix/). `.\scripts\local.ps1 test` runs every test.

## Knowledge management

Technicians record symptoms, causes and repairs; results count only once they are validated. The application then
suggests causes, shows similar cases, and estimates how reliable each solution is together with the uncertainty of that
estimate. See `docs/KNOWLEDGE_MANAGEMENT.md`.

## Languages

The whole application works in **English and French**: pages, messages, notifications, repair assistant, PDF, Excel and CSV.
The **EN | FR** switch is at the top of every page and on the sign-in page. The choice is remembered on the browser; the
first visit follows the language of the browser. Machine names, locations and texts typed by users are shown as typed.

To correct a French text, edit `src/main/resources/i18n/fr.po` (see `docs/ARCHITECTURE.md`).

## Demo accounts (local demo data only — password `Password123!`)
| User | Role |
|---|---|
| admin | ADMIN |
| manager | MANAGER |
| tech1, tech2 | TECHNICIAN |
| employee1..3 | EMPLOYEE |

Without `sample-data.sql`, create the first admin manually (see docs/INSTALLATION_GUIDE.md).

Administrators can update the organization label, support email, and default request priority from **Settings**.

## Documentation
`docs/` — PROJECT_AND_ROLE_GUIDE (project and permissions by role), PROJECT_OVERVIEW, `academic/` (French report and slides), ARCHITECTURE, DATABASE_DESIGN, KNOWLEDGE_MANAGEMENT, INSTALLATION_GUIDE, USER_GUIDE, TESTING, PROJECT_PROGRESS (status and known limitations).
