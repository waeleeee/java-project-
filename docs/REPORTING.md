# Maintenance reporting

Reports are available to ADMIN and MANAGER accounts at **Reports**. Filters include an inclusive request-creation
date range, equipment, equipment location, technician, and priority. Technician utilization uses scheduled dates
within the selected range. All report aggregates are computed by PostgreSQL; request drill-down uses database
pagination, and exports read request rows in fixed-size batches.

## KPI definitions

* **Average repair time (MTTR)** — arithmetic mean of `completion_date - start_date` for completed corrective interventions with
  both timestamps and `completion_date >= start_date`. If a technician is selected, only that technician's
  interventions are included.
* **Average response time** — arithmetic mean of the first recorded intervention start minus request creation time.
  Starts earlier than request creation are excluded as inconsistent data. The request creation date must be in the
  selected range. When a technician is selected, that technician's first valid start on each request is used.
* **Deadlines met (SLA, %)** — completed requests with a recorded completion no later than `sla_due_at`, divided by
  completed requests with a recorded completion, multiplied by 100.
* **Open requests** — count of requests in the selected request-creation cohort whose current status is not COMPLETED,
  REJECTED, or CANCELLED.
* **Preventive share (%)** — preventive requests divided by all preventive and corrective requests in the selected
  request-creation cohort, multiplied by 100.
* **Breakdowns by machine** — count of corrective requests in the selected request-creation cohort, grouped by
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

* **CSV** is plain data for other tools: one header row and one line per request, with the machine, the dates, the technician
  and the work done. It has no title or summary lines.
* **PDF** is a landscape A4 report. The first page holds the period, the filters, "What stands out", eight figures compared with
  the period before (green: better, red: worse) and two charts; machines, technicians and requests follow. "No data" is shown
  when a figure is unavailable. Noto Sans Arabic is embedded and ICU4J shapes and lays out Arabic text; the font's OFL license
  is included alongside the font resource.
* **Excel** contains Summary, Equipment, Technicians and Requests sheets with filters, frozen headers and real numbers, dates
  and percentages. The Requests sheet also gives the technician, the end of the work and the work done.

"What stands out" (`service/ReportFindings.java`) writes sentences from these figures only. A change is mentioned from 5% or
5 points.

Filter names, not database identifiers, are included in report exports.
