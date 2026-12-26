ALTER TABLE equipment
    ADD COLUMN IF NOT EXISTS required_specialty VARCHAR(100);

ALTER TABLE interventions
    ADD COLUMN IF NOT EXISTS estimated_duration_minutes INTEGER NOT NULL DEFAULT 120;

ALTER TABLE interventions
    ADD COLUMN IF NOT EXISTS planned_end_date TIMESTAMP;

UPDATE interventions
SET planned_end_date = scheduled_date + make_interval(mins => estimated_duration_minutes)
WHERE scheduled_date IS NOT NULL
  AND planned_end_date IS NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'ck_interventions_estimated_duration'
          AND conrelid = 'interventions'::regclass
    ) THEN
        ALTER TABLE interventions
            ADD CONSTRAINT ck_interventions_estimated_duration
            CHECK (estimated_duration_minutes BETWEEN 1 AND 10080);
    END IF;
END
$$;

ALTER TABLE maintenance_requests
    ADD COLUMN IF NOT EXISTS sla_due_at TIMESTAMP;

ALTER TABLE maintenance_requests
    ADD COLUMN IF NOT EXISTS sla_alerted_at TIMESTAMP;

INSERT INTO application_settings (setting_key, setting_value)
VALUES ('sla_hours_critical', '4'),
       ('sla_hours_high', '24'),
       ('sla_hours_medium', '72'),
       ('sla_hours_low', '168')
ON CONFLICT (setting_key) DO NOTHING;

UPDATE maintenance_requests
SET sla_due_at = created_at + CASE priority
    WHEN 'CRITICAL' THEN INTERVAL '4 hours'
    WHEN 'HIGH' THEN INTERVAL '24 hours'
    WHEN 'MEDIUM' THEN INTERVAL '72 hours'
    WHEN 'LOW' THEN INTERVAL '7 days'
END
WHERE sla_due_at IS NULL;

ALTER TABLE maintenance_requests
    ALTER COLUMN sla_due_at SET NOT NULL,
    ALTER COLUMN sla_due_at SET DEFAULT (CURRENT_TIMESTAMP + INTERVAL '72 hours');

CREATE INDEX IF NOT EXISTS idx_requests_sla_due_open
    ON maintenance_requests(sla_due_at)
    WHERE status NOT IN ('COMPLETED', 'REJECTED', 'CANCELLED');

CREATE TABLE IF NOT EXISTS technician_unavailability (
    id BIGSERIAL PRIMARY KEY,
    technician_id BIGINT NOT NULL REFERENCES users(id),
    starts_at TIMESTAMP NOT NULL,
    ends_at TIMESTAMP NOT NULL,
    reason VARCHAR(500) NOT NULL,
    created_by_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_technician_unavailability_window CHECK (starts_at < ends_at)
);

CREATE INDEX IF NOT EXISTS idx_technician_unavailability_window
    ON technician_unavailability(technician_id, starts_at, ends_at);

CREATE INDEX IF NOT EXISTS idx_interventions_schedule
    ON interventions(technician_id, scheduled_date, planned_end_date);
