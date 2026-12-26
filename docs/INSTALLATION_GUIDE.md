# Installation guide

## Requirements
JDK 17+, Maven 3.9+, PostgreSQL 13+ (tested target: 17), internet access for the first `mvn` run (dependencies + Tomcat 10.1 via Cargo).

## Steps
1. Create DB and schema: see README. `schema.sql` **drops and recreates** all tables.
   For an existing installation, apply any unapplied scripts under `database/migrations/`; these scripts preserve existing rows. V4 adds optimistic-lock columns, the active-intervention uniqueness constraint, and login-lockout storage. V4 refuses to proceed if existing data contains duplicate active interventions for one request; reassign those before retrying.
2. Configure credentials, in this order of precedence: environment variables `MAINTENIX_DB_URL`, `MAINTENIX_DB_USER`, `MAINTENIX_DB_PASSWORD`, then optional `src/main/resources/db.properties` (copy from `db.properties.example`; git-ignored). The app refuses to start without a password.
3. `mvn clean package` (runs unit tests) then `mvn cargo:run` → http://localhost:8080/maintenix/
   (or deploy `target/maintenix.war` on Tomcat 10.1+).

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
