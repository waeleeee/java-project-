ALTER TABLE maintenance_requests
    ADD COLUMN IF NOT EXISTS version INTEGER NOT NULL DEFAULT 0;

ALTER TABLE interventions
    ADD COLUMN IF NOT EXISTS version INTEGER NOT NULL DEFAULT 0;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM interventions
        WHERE status IN ('ASSIGNED', 'IN_PROGRESS')
        GROUP BY maintenance_request_id
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot apply V4: reassign duplicate active interventions before creating the unique index';
    END IF;
END
$$;

CREATE UNIQUE INDEX IF NOT EXISTS uq_interventions_one_active_per_request
    ON interventions(maintenance_request_id)
    WHERE status IN ('ASSIGNED', 'IN_PROGRESS');

CREATE TABLE IF NOT EXISTS login_attempts (
    username_key      CHAR(64) NOT NULL,
    remote_address    VARCHAR(45) NOT NULL,
    failed_attempts   SMALLINT NOT NULL DEFAULT 0 CHECK (failed_attempts BETWEEN 0 AND 5),
    window_started_at TIMESTAMP NOT NULL,
    locked_until      TIMESTAMP,
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (username_key, remote_address)
);

CREATE INDEX IF NOT EXISTS idx_login_attempts_locked_until ON login_attempts(locked_until);
