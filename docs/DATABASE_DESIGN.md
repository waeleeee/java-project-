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

-- knowledge management (V9 to V11)
equipment_types(id, name UQ, observation_days)      equipment.equipment_type_id→equipment_types
expert_qualifications(id, user_id→users, equipment_type_id→equipment_types)          UQ(user, type)
symptoms(id, name UQ, phenomenon)                   causes(id, name UQ, description)
solutions(id, equipment_type_id, cause_id, title, steps, status, replaces_id→solutions, created_by_id→users, version)
symptom_observations(id, maintenance_request_id, symptom_id, present, observed_by_id)  UQ(request, symptom)
cause_hypotheses(id, maintenance_request_id, cause_id, status, check_performed, primary_cause, ...)  UQ(request, cause)
repair_attempts(id, intervention_id, solution_id, immediate_result, check_performed, performed_by_id,
      observation_ends_on, follow_up_sent_at, reminder_sent_at, version)              UQ(intervention, solution)
outcome_feedback(id, repair_attempt_id, type, given_by_id, observed_on, details)      append-only
recurrences(id, repair_attempt_id, new_request_id→maintenance_requests, occurred_on, assessment, assessed_by_id, reason)
outcome_decisions(id, repair_attempt_id, outcome, basis, supporting_feedback_id, supporting_recurrence_id,
      decided_by_id, decided_at, reason, superseded_at)                               one current row per attempt
expert_reviews(id, solution_id, reviewer_id, stance, reason, superseded_at)           one current row per expert

-- photos (V12 and V13), always re-encoded as JPEG by util/PhotoFile.java
equipment_photos(equipment_id PK→equipment, image, thumbnail)      equipment.photo_updated_at is set when a photo exists
intervention_photos(id, intervention_id→interventions, stage BEFORE|DURING|AFTER, caption, image, thumbnail)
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

Knowledge integrity: composite foreign keys guarantee that the feedback or recurrence supporting a decision belongs to the
same repair. Rules that read several tables are triggers, because a `CHECK` constraint only sees its own row. Partial
unique indexes allow one current decision per repair, one current opinion per expert, one primary cause per request and
one published solution per title, cause and type.
