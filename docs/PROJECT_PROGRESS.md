# Project progress

## Phase status

| Phase | Status |
|---|---|
| Phase 1 — bug fixes and concurrency hardening | Complete |
| Phase 2 — advanced intervention planning | Complete |
| Phase 3 — preventive maintenance | Not started |
| Phase 4 — high-level reports | Not started |

## Phase 2 scope delivered

* Admins and managers can reassign and reschedule assigned or in-progress interventions with a mandatory reason. Recorded work remains visible in history, and the old/new technicians and stakeholders are notified.
* Interventions have estimated durations and planned end times. New or changed bookings are blocked when overlapping another booking or technician unavailability; no override is provided.
* Week/month calendars can be filtered by technician, equipment, and priority. Technicians are restricted to their own calendar.
* Workload displays scheduled hours. Technician suggestions rank availability, specialty match, and load.
* SLA targets are configurable in Settings, default to CRITICAL 4h, HIGH 24h, MEDIUM 72h, and LOW 168h, and are recalculated from request creation time when priority changes. Overdue alerts are generated.
* V5 backfills legacy intervention durations to 2 hours and SLA deadlines. It allows existing overlapping bookings while the application blocks future conflicts.

## Verification (local development)

* `mvn clean package` succeeded with **44 unit tests**, no failures.
* `.\scripts\run-postgres-integration-tests.ps1` succeeded against a separate, retained PostgreSQL test database: **44 unit tests and 9 PostgreSQL integration tests**, no failures. The integration run applied V4 and V5 transactionally and validated a backup of the isolated test database.
* Before V5 was applied to the local `maintenix` database, a custom-format backup was created and validated with `pg_restore --list`. V5 then applied successfully in one transaction with stop-on-first-error enabled.
* The app was rebuilt and started on port 8081. Admin login and the planning calendar, workload, availability, and SLA settings pages rendered. A technician saw only their own calendar even when another technician ID was supplied; direct access to availability returned HTTP 403. Port 8080 was not changed.
* The integration suite exercises booking conflicts, unavailability, legacy overlapping-booking migration, reassignment/history/notifications, SLA calculation, and overdue alerts. The local UI smoke check was not a full interactive reassignment workflow.

See `docs/TESTING.md` for test commands and manual verification steps, and `docs/INSTALLATION_GUIDE.md` for safe migration guidance.

## Remaining work

Phase 3 preventive maintenance and Phase 4 high-level reporting have not started. Testing on another environment and production deployment hardening remain outstanding.
