CREATE TABLE preventive_maintenance_plans (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(180) NOT NULL,
    equipment_id BIGINT NOT NULL REFERENCES equipment(id),
    created_by_id BIGINT NOT NULL REFERENCES users(id),
    frequency_days INTEGER NOT NULL CHECK (frequency_days BETWEEN 1 AND 3650),
    estimated_duration_minutes INTEGER NOT NULL
        CHECK (estimated_duration_minutes BETWEEN 1 AND 10080),
    next_due_date DATE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_preventive_plans_due
    ON preventive_maintenance_plans(next_due_date, id) WHERE active;
CREATE INDEX idx_preventive_plans_equipment
    ON preventive_maintenance_plans(equipment_id);

CREATE TABLE preventive_plan_checklist_items (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES preventive_maintenance_plans(id) ON DELETE CASCADE,
    position INTEGER NOT NULL CHECK (position > 0),
    item_text VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (plan_id, position)
);

ALTER TABLE maintenance_requests
    ADD COLUMN preventive_plan_id BIGINT REFERENCES preventive_maintenance_plans(id),
    ADD COLUMN preventive_due_date DATE,
    ADD COLUMN preventive_duration_minutes INTEGER,
    ADD CONSTRAINT ck_request_preventive_metadata CHECK (
        (preventive_plan_id IS NULL AND preventive_due_date IS NULL
            AND preventive_duration_minutes IS NULL)
        OR (preventive_plan_id IS NOT NULL AND preventive_due_date IS NOT NULL
            AND preventive_duration_minutes IS NOT NULL
            AND preventive_duration_minutes BETWEEN 1 AND 10080)
    );
CREATE UNIQUE INDEX uq_requests_preventive_plan_due
    ON maintenance_requests(preventive_plan_id, preventive_due_date)
    WHERE preventive_plan_id IS NOT NULL;

CREATE TABLE maintenance_request_checklist_items (
    id BIGSERIAL PRIMARY KEY,
    maintenance_request_id BIGINT NOT NULL REFERENCES maintenance_requests(id) ON DELETE CASCADE,
    position INTEGER NOT NULL CHECK (position > 0),
    item_text VARCHAR(500) NOT NULL,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP,
    completed_by_id BIGINT REFERENCES users(id),
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (maintenance_request_id, position),
    CONSTRAINT ck_request_checklist_completion_audit CHECK (
        (completed = FALSE AND completed_at IS NULL AND completed_by_id IS NULL)
        OR (completed = TRUE AND completed_at IS NOT NULL AND completed_by_id IS NOT NULL)
    )
);
CREATE INDEX idx_request_checklist_request
    ON maintenance_request_checklist_items(maintenance_request_id, position);
