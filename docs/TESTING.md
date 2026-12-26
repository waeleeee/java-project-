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
partial unique index, and concurrent transaction behavior are not covered by an automated database integration suite.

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

## Phase 1 PostgreSQL checks still requiring an integration environment
* Apply `database/migrations/V4__phase1_concurrency_and_login_lockout.sql` to an existing database before deploying.
* Verify a fifth wrong password for one username/IP is locked, another IP remains independent, and a successful login clears only its own counter.
* Verify simultaneous assignments for one request yield at most one active intervention and the losing request shows the conflict alert.
* Complete one of two in-progress interventions on the same equipment and verify the equipment remains `UNDER_MAINTENANCE`; verify `OUT_OF_SERVICE` remains unchanged.
