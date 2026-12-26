CREATE INDEX IF NOT EXISTS idx_requests_created_at_id
    ON maintenance_requests(created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_interventions_scheduled_report
    ON interventions(scheduled_date, technician_id)
    WHERE status IN ('ASSIGNED', 'IN_PROGRESS', 'COMPLETED');
CREATE INDEX IF NOT EXISTS idx_interventions_completed_request
    ON interventions(maintenance_request_id, completion_date)
    WHERE status = 'COMPLETED' AND completion_date IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_interventions_request_started
    ON interventions(maintenance_request_id, start_date)
    WHERE start_date IS NOT NULL;
