# Project progress

## Phase status

| Phase | Status |
|---|---|
| Phase 1 — bug fixes and concurrency hardening | Complete |
| Phase 2 — advanced intervention planning | Complete |
| Phase 3 — preventive maintenance | Complete |
| Phase 4 — high-level reports | Complete |

## Phase 3 — preventive maintenance

* Admins and managers can create and manage equipment-specific plans with a frequency in days, checklist, duration,
  next due date, and active flag.
* The 15-minute scheduler creates a preventive request for the plan creator. A unique plan/due-date constraint and
  transactional row locking make generation idempotent.
* Catch-up creates only one request for the earliest overdue date, records the later missed dates in maintenance
  history, and advances to the first future due date.
* The generated request keeps a checklist snapshot. Technicians complete it from their own intervention; completion
  is rejected while any checklist item remains unfinished.

## Phase 4 — high-level reports

* Admins and managers can filter reports by date range, equipment, location, technician, and priority.
* Reports include current/previous-period KPI values, equipment failures/downtime, technician utilization, paginated
  request drill-down, and CSV/PDF exports.
* Aggregates are computed by PostgreSQL queries; drill-down and exports use bounded database pages.
* KPI formulas and date semantics are documented in `REPORTING.md`. V7 adds report-oriented indexes.

## Verification (local development)

* `mvn clean package` succeeded with **49 unit tests**, no failures.
* The PostgreSQL integration runner passed **49 unit tests and 15 PostgreSQL integration tests** against a separate,
  retained database. The latest successful run used `maintenix_phase1_it_20261227_010857_3805`; its pre-migration
  backup passed `pg_restore --list`, and V4, V5, V6, and V7 were applied to that isolated database transactionally.
* Before V6 was applied to the local `maintenix` database, a separate custom-format backup was validated with
  `pg_restore --list`. V6 applied transactionally and its preventive-plan/checklist tables were verified.
* Before V7 was applied to the local `maintenix` database, another custom-format backup was validated with
  `pg_restore --list`. V7 applied transactionally; all four expected report indexes were verified.
* A first report integration run exposed a test-fixture date-boundary issue around midnight. The fixture was corrected
  to use stable same-day timestamps, and the full integration runner then passed.
* Manual browser smoke testing used the separate local database `maintenix_ui_it_20261227_010300_7421`, not the
  existing `maintenix` database. Admin and manager accessed preventive plans and reports; the technician saw the
  checklist completion guard, completed both labeled checklist items, and completed the intervention with its work
  record. Filtered reports returned the labeled test request, and CSV/PDF exports returned HTTP 200.
* That browser run exposed a JSP EL property error on report filters and noisy KPI values for demo timestamps. The
  filter bean now exposes JavaBean getters, inconsistent negative intervals are excluded from time aggregates, and
  report metrics display at most two fractional digits.

## Backup locations

* Before local V6: `C:\Users\Wael_\Documents\MAINTENIX-backups\maintenix-before-v6-20261227_005223.dump`
* Before local V7: `C:\Users\Wael_\Documents\MAINTENIX-backups\maintenix-before-v7-20261227_005237.dump`
* Successful isolated-test baseline: `C:\Users\Wael_\Documents\MAINTENIX-backups\maintenix_phase1_it_20261227_010857_3805-before-v4.dump`

Backups and test databases are retained. Do not run `schema.sql` or `sample-data.sql` against an existing installation.
