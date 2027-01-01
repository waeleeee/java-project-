# Installation guide

## Requirements
JDK 17+, Maven 3.9+, PostgreSQL 13+ (tested target: 17), internet access for the first `mvn` run (dependencies + Tomcat 10.1 via Cargo).

## Steps
1. Create DB and schema: see README. `schema.sql` **drops and recreates** all tables.
   Never run `schema.sql` or `sample-data.sql` on an existing installation. Before applying a migration to an existing database, make and validate a custom-format backup:
   ```powershell
   pg_dump --format=custom --file=maintenix-before-migration.dump --host=localhost --username=postgres maintenix
   pg_restore --list maintenix-before-migration.dump
   ```
   Apply each unapplied migration separately, in order, with `psql --single-transaction --set ON_ERROR_STOP=1 --dbname=maintenix --file=database/migrations/<migration>.sql`. Stop if the backup validation or migration fails.
   V4 adds optimistic-lock columns, the active-intervention uniqueness constraint, and login-lockout storage. V4 refuses to proceed if existing data contains duplicate active interventions for one request; reassign those before retrying.
   V5 adds planned duration/end, configurable SLA deadlines and overdue alerts, and technician unavailability. Existing interventions are backfilled to 2 hours. V5 deliberately does not add a database overlap constraint, so legacy overlapping bookings do not make the migration fail; new/changed bookings are checked and blocked by the application. Default SLA targets are CRITICAL 4 hours, HIGH 24 hours, MEDIUM 72 hours, and LOW 7 calendar days. Admins can edit these in Settings.
   V6 adds preventive maintenance plans and checklist snapshots. Its scheduler creates one request for the earliest overdue due date, records any additional skipped dates in equipment history, and advances to the first future due date.
   V7 adds indexes for request-date report filters and intervention schedule/completion/start aggregates.
   V8 adds the reason given when a request is rejected or put on hold.
   V9 to V11 add the knowledge module (lists, capture, validation). They create new tables and one nullable column on `equipment`; existing rows are not changed. Afterwards, give each machine a type in **Equipment → Edit**.
   V12 and V13 add the photos of machines and of repairs. They create two tables and one nullable column on `equipment`; existing rows are not changed. Photos are stored in the database, so they are part of its backup.
2. Configure credentials, in this order of precedence: environment variables `MAINTENIX_DB_URL`, `MAINTENIX_DB_USER`, `MAINTENIX_DB_PASSWORD`, then optional `src/main/resources/db.properties` (copy from `db.properties.example`; git-ignored). The app refuses to start without a password.
3. `mvn clean package` (runs unit tests) then `mvn cargo:run` → http://localhost:8080/maintenix/
   (or deploy `target/maintenix.war` on Tomcat 10.1+).

The opt-in PostgreSQL integration suite also runs migration checks, but only against a newly created, isolated `maintenix_phase1_it_*` database. See `docs/TESTING.md`.

## Without demo data: create the first admin
Generate a BCrypt hash (for example with this project's test classpath or any BCrypt tool), then:
```sql
INSERT INTO roles(name) VALUES ('ADMIN'),('MANAGER'),('TECHNICIAN'),('EMPLOYEE');
INSERT INTO users(username,email,password,first_name,last_name,role)
VALUES ('admin','admin@example.com','<bcrypt-hash>','Admin','User','ADMIN');
```
## Troubleshooting
* `Database password not configured` → set `MAINTENIX_DB_PASSWORD` in the shell that starts Maven/Tomcat.
* `ClassNotFoundException: jakarta.servlet...` / 404 on everything → Tomcat 9 or older is used; use 10.1+.
* `relation "users" does not exist` → `schema.sql` was not executed on the database named in the URL.
