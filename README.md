# MAINTENIX

Web-based maintenance intervention management system (Java academic project).
Jakarta EE 10 (Servlets + JSP/JSTL) · JPA/Hibernate 6.5 · PostgreSQL · Maven · Tomcat 10.1.

## Quick start

```bash
# 1. database (PostgreSQL 13+)
createdb -U postgres maintenix
psql -U postgres -d maintenix -f database/schema.sql
psql -U postgres -d maintenix -f database/sample-data.sql      # optional demo data
# for an existing database, apply each new script in database/migrations/
psql -U postgres -d maintenix -f database/migrations/V1__application_settings.sql
psql -U postgres -d maintenix -f database/migrations/V2__notification_target_path.sql
psql -U postgres -d maintenix -f database/migrations/V3__backfill_notification_target_paths.sql

# 2. credentials: environment variables (never committed)
export MAINTENIX_DB_PASSWORD='your-postgres-password'          # Windows PowerShell: $env:MAINTENIX_DB_PASSWORD='...'
# optional: MAINTENIX_DB_URL (default jdbc:postgresql://localhost:5432/maintenix), MAINTENIX_DB_USER (default postgres)

# 3. run (downloads Tomcat 10.1 once via Cargo)
mvn clean package cargo:run
# open http://localhost:8080/maintenix/
```

Alternative: `mvn clean package`, then copy `target/maintenix.war` into the `webapps/` folder of a local **Tomcat 10.1+** (Jakarta namespace; Tomcat 9 will NOT work).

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
`docs/` — PROJECT_AND_ROLE_GUIDE (project and permissions by role), PROJECT_OVERVIEW, ARCHITECTURE, DATABASE_DESIGN, INSTALLATION_GUIDE, USER_GUIDE, TESTING, PROJECT_PROGRESS (status and known limitations).
