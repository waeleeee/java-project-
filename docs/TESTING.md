# Testing

## Automated unit tests
Run `mvn test`. The current suite has **44 JUnit 5 tests** covering:

* Request workflow transitions, access policies, CSRF behavior, and refreshed authentication state.
* Login lockout policy, active-intervention user deactivation/role-change guards, and persistence conflict mapping.
* Intervention completion status/history behavior and optimistic version metadata.
* Schedule overlap and technician-unavailability rules, mandatory planning reasons, and SLA target/date calculations.
* Settings validation, notifications, date utilities, and database pagination.

## PostgreSQL integration tests
Run `.\scripts\run-postgres-integration-tests.ps1` from PowerShell. It creates a uniquely named
`maintenix_phase1_it_*` database and refuses to use the local `maintenix` database. Only that new test database is
initialized. The script saves and validates a pre-V4 custom-format backup, applies V4 and V5 separately in
single transactions, and runs `mvn -Ppostgres-integration verify`. It intentionally retains the test database and
backup for inspection. The PostgreSQL password is requested with hidden input unless
`MAINTENIX_TEST_DB_PASSWORD` is set for the current PowerShell process.

The integration suite currently has **9 tests**:

* Concurrent assignment requests for one maintenance request yield exactly one successful active intervention and one clear conflict.
* The V4 partial unique index allows completed history but rejects a second active intervention (`23505`).
* V5 backfills legacy intervention durations to 2 hours and SLA deadlines from request creation/priority without rejecting old overlapping bookings.
* New overlapping bookings and bookings during technician unavailability are rejected.
* Technician suggestions prioritize availability and equipment-specialty match.
* In-progress reassignment keeps recorded work/history and notifies both technicians.
* Request creation, priority changes, configurable targets, and overdue notifications use the configured SLA deadline.

## Manual UI verification (local Tomcat + PostgreSQL)
Use the demo accounts documented in `PROJECT_AND_ROLE_GUIDE.md` only on a local demo database.

1. As `employee1`, create a request. As `manager`, review it and change its priority; confirm the SLA deadline reflects the new priority.
2. From the request page, open planning, assign a technician and a future start time/duration. Try an overlapping time or a technician with recorded unavailability; both should be blocked with a clear message.
3. As `admin` or `manager`, open **Planning** and **Workload**. Switch week/month views and filter by technician, equipment, and priority. Check scheduled hours and ranked suggestions.
4. Open an assigned intervention and change its technician or schedule. Supply a reason. For in-progress work, verify the old notes/work remain in history and both technicians receive notifications.
5. As `admin`, open **Settings** and change SLA hours. Verify new requests use the configured values and overdue requests produce an alert.
6. As a technician, open **My calendar** and confirm another technician's calendar cannot be selected or accessed. Verify employee access to planning/settings is denied and POST requests without `_csrf` receive HTTP 403.

See `PROJECT_PROGRESS.md` for the latest executed test and deployment status. Do not run `schema.sql` or `sample-data.sql` against an existing installation.
