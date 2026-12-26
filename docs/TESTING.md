# Testing

## Automated (`mvn test`) — 34 JUnit 5 tests
* `RequestWorkflowTest` — allowed/forbidden status transitions.
* `SecurityServiceTest` — BCrypt hashing/verification, demo hash, CSRF token uniqueness, role checks.
* `NotificationUpdatesServletTest` — notification update authorization and response behavior.
* `NotificationTest` — notification target-path validation.
* `DatesTest` — date formatting/parsing.
* `ApplicationSettingsServiceTest` — organization name, support email, and default-priority validation.
* `PageTest` — page slicing, empty/out-of-range pages, and invalid page numbers.
* `AuthFilterTest` — authenticated session role refresh and disabled-account invalidation.
* `LoginAttemptPolicyTest` — threshold, lock duration, expiry, and username-key normalization.
* `UserServiceActiveInterventionsTest` — role/deactivation guard lists active intervention IDs and request titles.
* `InterventionPhase1Test` — completion equipment status, optimistic version metadata, and history linkage.
* `PersistenceConflictTest` — stale-write and duplicate-active-assignment conflicts are mapped to clear messages.

The Phase 1 regression tests exercise the policy and persistence-conflict mapping in-process. The PostgreSQL migration,
partial unique index, and concurrent transaction behavior are also covered by the opt-in PostgreSQL integration suite.

## PostgreSQL integration tests
Run `.\scripts\run-postgres-integration-tests.ps1` from PowerShell. The script creates a uniquely named
`maintenix_phase1_it_*` database, initializes only that new database, saves and validates a pre-V4 backup, applies V4
in one transaction, and runs `mvn -Ppostgres-integration verify`. It refuses to use the `maintenix` database and
does not drop the test database afterward. The PostgreSQL password is requested with hidden input unless
`MAINTENIX_TEST_DB_PASSWORD` is already set in the PowerShell process.

* `Phase1PostgresIT.concurrentAssignmentsProduceOneSuccessAndOneClearConflict` — races two calls to the real
  assignment service and verifies one commit, one user-facing conflict, and only one active intervention.
* `Phase1PostgresIT.v4PartialUniqueIndexRejectsASecondActiveIntervention` — verifies the V4 partial unique index
  allows completed history but rejects a second active intervention with PostgreSQL constraint `23505`.

## Manual test script (needs PostgreSQL + Tomcat)
1. Log in as `employee1` → create a request → it appears as NEW; log out.
2. `manager` → notification badge shows → approve it (set priority) → assign `tech1` with a date.
3. `tech1` → intervention → Start → progress 50 + note → Complete without "work performed" must be refused → fill it → Complete.
4. `employee1` → request COMPLETED + notification. `admin` → equipment history shows assignment, start, and completion; Reports shows the completed intervention.
5. Permissions: as `employee1` open `/maintenix/users` and `/maintenix/reports` → 403. As `tech2` open `tech1`'s intervention URL → 403.
6. Submit any POST form without the hidden `_csrf` field (e.g. with curl) → 403.

## What has been verified in this iteration
* `mvn package` succeeds and all 34 unit tests pass.
* PostgreSQL 17 and Tomcat 10.1 run with the demo schema/data; admin, manager, technician, and employee accounts can log in.
* Administrator dashboard, requests, request form, interventions, equipment, reports, technicians, notifications, users, and settings pages return HTTP 200.
* Employee access to `/settings` is denied with HTTP 403.
* Saving a non-default priority updates the new-request form; settings were then restored to demo defaults.
* A duplicate username is rejected while the submitted name, username, email, and role remain in the form; the password is cleared.
* HTTP end-to-end lifecycle passed: employee created a request; manager approved it and assigned `tech1`; `tech1` started work, saved 50% progress, was blocked from completing without work details, then completed it; employee saw the completion status and notification.
* The completed request appeared in HVAC Unit 2 maintenance history and Reports; the equipment returned to `OPERATIONAL`.
* An unassigned technician and an employee were denied restricted pages with HTTP 403; a POST without `_csrf` was rejected; admin user management returned HTTP 200.

This HTTP workflow was run successfully once; it is not yet a repeatable automated PostgreSQL integration test. The local demo database retains one clearly titled, completed `HTTP-Lifecycle-*` test request for inspection. See `PROJECT_PROGRESS.md` for current status.

## PostgreSQL integration results
* `mvn -Ppostgres-integration verify` passed: 34 unit tests and 2 PostgreSQL integration tests, with no failures.
* The runner validated a 30,708-byte pre-V4 backup for its isolated test database, then applied V4 transactionally. The database and backup are retained for inspection.
* PostgreSQL integration coverage does not currently exercise persisted login-lockout counters or equipment status after multiple concurrent interventions.
