# Testing

## Automated unit tests

Run `mvn test`. The current suite has **69 JUnit 5 tests** covering knowledge calculations (checked against hand-calculated values), request workflows and permissions, authentication and
lockout, intervention concurrency and planning, preventive-plan validation and catch-up rules, reporting KPI formulas,
settings, notifications, dates, database pagination, and PDF/XLSX export structure.

## PostgreSQL integration tests

Run `.\scripts\run-postgres-integration-tests.ps1` from PowerShell. It creates a uniquely named
`maintenix_phase1_it_*` database and refuses to use the local `maintenix` database. It initializes only that new
database from `database/test-pre-v4-schema.sql`, creates and validates a pre-migration custom-format backup, then
applies every later migration in single transactions before running `mvn -Ppostgres-integration verify`. The database and
backup are retained for inspection; the script never drops or resets them.

On the prepared computer, `.\scripts\local.ps1 test` does the same on a private server inside `.local`. Its latest run
passed **69 unit tests and 43 PostgreSQL integration tests**. One logged "duplicate key" error is expected: it comes from
the test that assigns the same request twice at once.

The knowledge tests cover the whole life of a repair result, permissions, two managers ruling at the same time, and
attempts to invent or rewrite evidence with direct SQL.

* V4 concurrency constraint and concurrent active-intervention assignment.
* V5 legacy duration/SLA backfill, booking conflicts, unavailability, reassignment history, and notifications.
* V6 preventive plan catch-up/idempotency, skipped-date history, checklist snapshots, ownership, completion validation,
  and database constraints.
* V7 report filters, database aggregates, date-range behavior, pagination, indexes, CSV escaping, and valid PDF output.
* In-progress response-time calculation, paginated PDF layout/font embedding, and XLSX sheet structure, styles,
  filters, frozen headers, and typed values.

`ReportExportPreviewTest` is database-independent. If `MAINTENIX_REPORT_SAMPLE_DIR` is set while running `mvn test`,
it writes a multi-page PDF, an XLSX workbook, and PNG previews of the PDF summary and request-table pages. Its preview
data uses English/French text only.

The PostgreSQL test password is requested with hidden input unless `MAINTENIX_TEST_DB_PASSWORD` is set only for the
current PowerShell process.

## Manual UI verification (local Tomcat + PostgreSQL)

Use an administrator or manager account for planning and reporting, and a technician account for the technician-only
flows. Do not run `schema.sql` or `sample-data.sql` against an existing installation.

1. Open **Preventive plans**, create a plan with a checklist, then inspect its next due date and active state.
2. Run or wait for the scheduled generator. Open the generated request and intervention; verify the checklist snapshot
   is present and unfinished items prevent completion.
3. As the assigned technician, complete the checklist and intervention. Confirm its history links back to the request.
4. Open **Reports**, set date/equipment/location/technician/priority filters, inspect the KPI trends and drill-down
   pages, then download CSV, PDF, and XLSX. CSV should contain only one request table; PDF should be landscape A4 with
   page numbers and repeated table headings; XLSX should contain Summary, Equipment, Technicians, and Requests.
5. As a technician, verify that planning/report administration links and other technicians' calendars are not exposed.
   Confirm employee access is denied and POST requests without `_csrf` receive HTTP 403.

See `PROJECT_PROGRESS.md` for the latest executed local build, integration, migration, and UI checks.

The latest browser smoke test used the separate local database `maintenix_ui_it_20261227_010300_7421`, not the
existing `maintenix` database. Admin and manager accessed preventive plans and reports; the technician checklist
blocked early completion, then allowed completion after both labeled test items were checked. Filtered reports
returned the labeled test request, and CSV/PDF exports returned HTTP 200.
