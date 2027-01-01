-- Why a request was rejected or put on hold (shown to the requester).
ALTER TABLE maintenance_requests
    ADD COLUMN IF NOT EXISTS review_reason VARCHAR(500);

-- Employees cannot open intervention pages: point their existing notifications at the request instead.
UPDATE notifications n
SET target_path = '/requests/view?id=' || i.maintenance_request_id
FROM interventions i, users u
WHERE u.id = n.user_id
  AND u.role = 'EMPLOYEE'
  AND n.target_path = '/interventions/view?id=' || i.id;
