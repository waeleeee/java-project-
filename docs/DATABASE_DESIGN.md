# Database design (PostgreSQL)

```
roles(id, name UNIQUE)                      ← reference list (users.role holds the same value)
users(id, username UQ, email UQ, password[bcrypt], first_name, last_name, role→roles.name,
      enabled, specialty, available)
equipment(id, name, description, serial_number UQ, status, location, purchase_date, assigned_to_user_id→users)
maintenance_requests(id, title, description, equipment_id→equipment, requester_id→users,
      priority, status, assigned_technician_id→users, version, preventive_plan_id→preventive_maintenance_plans,
      preventive_due_date, preventive_duration_minutes)
preventive_maintenance_plans(id, name, equipment_id→equipment, created_by_id→users,
      frequency_days, estimated_duration_minutes, next_due_date, active, version)
preventive_plan_checklist_items(id, plan_id→preventive_maintenance_plans, position, item_text)
maintenance_request_checklist_items(id, maintenance_request_id→maintenance_requests, position, item_text,
      completed, completed_at, completed_by_id→users, version)
interventions(id, maintenance_request_id→maintenance_requests, technician_id→users, assigned_by_id→users,
      priority, status, progress_percent 0-100, work_performed, notes, scheduled_date, start_date, completion_date,
      version)
login_attempts(username_key[SHA-256], remote_address, failed_attempts, window_started_at, locked_until)
notifications(id, user_id→users, title, message, is_read)
maintenance_history(id, equipment_id→equipment, intervention_id→interventions, action, details,
      changed_by_user_id→users, changed_at)
```
Every table also has `created_at`, `updated_at`. Enums (`status`, `priority`) are stored as strings with `CHECK` constraints.

Cardinalities: user 1—N requests (requester); equipment 1—N requests; request 1—N interventions (re-assignment keeps history);
technician 1—N interventions; user 1—N notifications; equipment 1—N history rows.
Equipment has 1—N preventive plans. Each plan owns ordered checklist definitions; each generated request stores an
independent ordered checklist snapshot so later plan edits cannot change existing work.

Indexes on: users.role, equipment.status, requests (equipment, requester, status, priority, technician),
interventions (request, technician, status), a partial unique intervention-request index for active statuses,
preventive plans (active due date, equipment), unique preventive request (plan, due date), request checklist
(request, position), request creation time, intervention schedule/completion/start dates,
login_attempts.locked_until, notifications (user, is_read), history.equipment_id.

Requests and interventions have JPA optimistic-lock versions. The active-intervention unique index prevents more than one
`ASSIGNED` or `IN_PROGRESS` intervention for a request. Login failure records are keyed by the normalized username's
SHA-256 digest and the client's remote IP; successful login deletes that pair's counter.

The preventive scheduler locks at most 100 due plans per transaction and creates one request for the earliest overdue
date. Additional overdue dates are recorded in `maintenance_history`; the next due date advances to the first date
after the scheduler's current date. A unique plan/date index is the final idempotency guard.

Known simplification: `maintenance_requests.assigned_technician_id` duplicates the technician of the active intervention
(used for fast role-scoped filtering); it is only written by `InterventionService.assign`.
