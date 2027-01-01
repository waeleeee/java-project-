# Maintenance reporting

Reports are available to ADMIN and MANAGER accounts at **Reports**. Filters include an inclusive request-creation
date range, equipment, equipment location, technician, and priority. Technician utilization uses scheduled dates
within the selected range. All report aggregates are computed by PostgreSQL; request drill-down uses database
pagination, and exports read request rows in fixed-size batches.

## KPI definitions

* **MTTR (minutes)** — arithmetic mean of `completion_date - start_date` for completed corrective interventions with
  both timestamps and `completion_date >= start_date`. If a technician is selected, only that technician's
  interventions are included.
* **Response time (minutes)** — arithmetic mean of the first recorded intervention start minus request creation time.
  Starts earlier than request creation are excluded as inconsistent data. The request creation date must be in the
  selected range. When a technician is selected, that technician's first valid start on each request is used.
* **SLA compliance (%)** — completed requests with a recorded completion no later than `sla_due_at`, divided by
  completed requests with a recorded completion, multiplied by 100.
* **Backlog** — count of requests in the selected request-creation cohort whose current status is not COMPLETED,
  REJECTED, or CANCELLED.
* **Preventive ratio (%)** — preventive requests divided by all preventive and corrective requests in the selected
  request-creation cohort, multiplied by 100.
* **Failures per equipment** — count of corrective requests in the selected request-creation cohort, grouped by
  equipment.
* **Downtime** — sum of completed corrective intervention intervals (`completion_date - start_date`) where
  `completion_date >= start_date`, shown in hours overall and per equipment. Preventive work is excluded.
* **Technician utilization (%)** — for each technician, the estimated minutes of ASSIGNED, IN_PROGRESS, or
  COMPLETED interventions scheduled in the selected calendar range, divided by
  `40 hours × 60 minutes × selected calendar days / 7`, multiplied by 100. The displayed average is the arithmetic
  mean across the technicians matching the filters.

If a metric has no qualifying observations, the UI displays an em dash instead of treating the missing value as zero.
Each trend compares the selected range with the immediately preceding range of equal calendar-day length.

Response time uses the first recorded intervention start at or after request creation, regardless of whether the
intervention is still `IN_PROGRESS` or has been completed. Therefore, an in-progress request contributes a numeric
response time when it has a valid recorded start; the metric is unavailable only when the matching requests have no
qualifying starts.

* **CSV** is plain request data: one matching-request table, one header row, and no report-summary or KPI sections.
* **PDF** is a landscape A4 report. It includes the organization, report period, generation time, filter names, KPI
  values and trends, comparison charts, equipment/technician/request tables, repeated table headers, and page numbers.
  “No data” is shown when a metric is unavailable. Noto Sans Arabic is embedded and ICU4J shapes and lays out Arabic
  text; the font's OFL license is included alongside the font resource.
* **XLSX** contains Summary, Equipment, Technicians, and Requests sheets. Tables have styled, frozen, filterable
  headers, explicit column widths, and numeric/date cell values. Missing summary metrics are labeled “No data”.

Filter names, not database identifiers, are included in report exports.
