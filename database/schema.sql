-- MAINTENIX database schema (PostgreSQL 13+)
-- Usage:  createdb maintenix && psql -d maintenix -f database/schema.sql
-- The application does NOT create or alter tables (hibernate.hbm2ddl.auto=none).

DROP TABLE IF EXISTS maintenance_history CASCADE;
DROP TABLE IF EXISTS maintenance_request_checklist_items CASCADE;
DROP TABLE IF EXISTS technician_unavailability CASCADE;
DROP TABLE IF EXISTS notifications CASCADE;
DROP TABLE IF EXISTS interventions CASCADE;
DROP TABLE IF EXISTS maintenance_requests CASCADE;
DROP TABLE IF EXISTS preventive_plan_checklist_items CASCADE;
DROP TABLE IF EXISTS preventive_maintenance_plans CASCADE;
DROP TABLE IF EXISTS login_attempts CASCADE;
DROP TABLE IF EXISTS equipment CASCADE;
DROP TABLE IF EXISTS users CASCADE;
DROP TABLE IF EXISTS roles CASCADE;
DROP TABLE IF EXISTS application_settings CASCADE;

-- Reference table of role names (users.role stores the same value as an enum string)
CREATE TABLE roles (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(20)  NOT NULL UNIQUE CHECK (name IN ('ADMIN','MANAGER','TECHNICIAN','EMPLOYEE')),
    description VARCHAR(255),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE users (
    id         BIGSERIAL PRIMARY KEY,
    username   VARCHAR(50)  NOT NULL UNIQUE,
    email      VARCHAR(100) NOT NULL UNIQUE,
    password   VARCHAR(255) NOT NULL,              -- BCrypt hash, never plaintext
    first_name VARCHAR(50),
    last_name  VARCHAR(50),
    role       VARCHAR(20)  NOT NULL REFERENCES roles(name),
    enabled    BOOLEAN      NOT NULL DEFAULT TRUE,
    specialty  VARCHAR(100),                       -- technicians
    available  BOOLEAN      NOT NULL DEFAULT TRUE, -- technicians
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_users_role ON users(role);

CREATE TABLE equipment (
    id                  BIGSERIAL PRIMARY KEY,
    name                VARCHAR(100) NOT NULL,
    description         VARCHAR(500),
    serial_number       VARCHAR(50) UNIQUE,
    status              VARCHAR(30) NOT NULL DEFAULT 'OPERATIONAL'
                        CHECK (status IN ('OPERATIONAL','UNDER_MAINTENANCE','OUT_OF_SERVICE')),
    location            VARCHAR(100),
    purchase_date       DATE,
    assigned_to_user_id BIGINT REFERENCES users(id),
    required_specialty  VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_equipment_status ON equipment(status);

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

CREATE TABLE maintenance_requests (
    id                     BIGSERIAL PRIMARY KEY,
    title                  VARCHAR(200) NOT NULL,
    description            TEXT,
    equipment_id           BIGINT NOT NULL REFERENCES equipment(id),
    requester_id           BIGINT NOT NULL REFERENCES users(id),
    priority               VARCHAR(20) NOT NULL DEFAULT 'MEDIUM' CHECK (priority IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    status                 VARCHAR(30) NOT NULL DEFAULT 'NEW'
                           CHECK (status IN ('NEW','PENDING','APPROVED','ASSIGNED','IN_PROGRESS','COMPLETED','REJECTED','CANCELLED')),
    assigned_technician_id BIGINT REFERENCES users(id),
    version                INTEGER NOT NULL DEFAULT 0,
    preventive_plan_id     BIGINT REFERENCES preventive_maintenance_plans(id),
    preventive_due_date    DATE,
    preventive_duration_minutes INTEGER,
    CONSTRAINT ck_request_preventive_metadata CHECK (
        (preventive_plan_id IS NULL AND preventive_due_date IS NULL
            AND preventive_duration_minutes IS NULL)
        OR (preventive_plan_id IS NOT NULL AND preventive_due_date IS NOT NULL
            AND preventive_duration_minutes IS NOT NULL
            AND preventive_duration_minutes BETWEEN 1 AND 10080)
    ),
    sla_due_at             TIMESTAMP NOT NULL DEFAULT (CURRENT_TIMESTAMP + INTERVAL '72 hours'),
    sla_alerted_at         TIMESTAMP,
    review_reason          VARCHAR(500),          -- why it was rejected or put on hold
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_requests_equipment ON maintenance_requests(equipment_id);
CREATE INDEX idx_requests_requester ON maintenance_requests(requester_id);
CREATE INDEX idx_requests_status    ON maintenance_requests(status);
CREATE INDEX idx_requests_priority  ON maintenance_requests(priority);
CREATE INDEX idx_requests_tech      ON maintenance_requests(assigned_technician_id);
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

CREATE TABLE interventions (
    id                     BIGSERIAL PRIMARY KEY,
    maintenance_request_id BIGINT NOT NULL REFERENCES maintenance_requests(id),
    technician_id          BIGINT NOT NULL REFERENCES users(id),
    assigned_by_id         BIGINT REFERENCES users(id),
    priority               VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    work_performed         TEXT,
    progress_percent       INT NOT NULL DEFAULT 0 CHECK (progress_percent BETWEEN 0 AND 100),
    notes                  TEXT,
    scheduled_date         TIMESTAMP,
    estimated_duration_minutes INTEGER NOT NULL DEFAULT 120
                               CHECK (estimated_duration_minutes BETWEEN 1 AND 10080),
    planned_end_date       TIMESTAMP,
    start_date             TIMESTAMP,
    completion_date        TIMESTAMP,
    status                 VARCHAR(30) NOT NULL DEFAULT 'ASSIGNED',
    version                INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_interventions_request ON interventions(maintenance_request_id);
CREATE INDEX idx_interventions_tech    ON interventions(technician_id);
CREATE INDEX idx_interventions_status  ON interventions(status);
CREATE INDEX idx_interventions_schedule ON interventions(technician_id, scheduled_date, planned_end_date);
CREATE INDEX idx_interventions_scheduled_report
    ON interventions(scheduled_date, technician_id)
    WHERE status IN ('ASSIGNED', 'IN_PROGRESS', 'COMPLETED');
CREATE INDEX idx_interventions_completed_request
    ON interventions(maintenance_request_id, completion_date)
    WHERE status = 'COMPLETED' AND completion_date IS NOT NULL;
CREATE INDEX idx_interventions_request_started
    ON interventions(maintenance_request_id, start_date)
    WHERE start_date IS NOT NULL;
CREATE UNIQUE INDEX uq_interventions_one_active_per_request
    ON interventions(maintenance_request_id)
    WHERE status IN ('ASSIGNED','IN_PROGRESS');

CREATE TABLE login_attempts (
    username_key      CHAR(64) NOT NULL,
    remote_address    VARCHAR(45) NOT NULL,
    failed_attempts   SMALLINT NOT NULL DEFAULT 0 CHECK (failed_attempts BETWEEN 0 AND 5),
    window_started_at TIMESTAMP NOT NULL,
    locked_until      TIMESTAMP,
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (username_key, remote_address)
);
CREATE INDEX idx_login_attempts_locked_until ON login_attempts(locked_until);

CREATE TABLE technician_unavailability (
    id           BIGSERIAL PRIMARY KEY,
    technician_id BIGINT NOT NULL REFERENCES users(id),
    starts_at    TIMESTAMP NOT NULL,
    ends_at      TIMESTAMP NOT NULL,
    reason       VARCHAR(500) NOT NULL,
    created_by_id BIGINT NOT NULL REFERENCES users(id),
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (starts_at < ends_at)
);
CREATE INDEX idx_technician_unavailability_window
    ON technician_unavailability(technician_id, starts_at, ends_at);

CREATE TABLE notifications (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users(id),
    title      VARCHAR(200) NOT NULL,
    message    TEXT,
    target_path VARCHAR(300),
    is_read    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_notifications_user ON notifications(user_id, is_read);

CREATE TABLE maintenance_history (
    id                 BIGSERIAL PRIMARY KEY,
    equipment_id       BIGINT NOT NULL REFERENCES equipment(id),
    intervention_id    BIGINT REFERENCES interventions(id),
    action             VARCHAR(200) NOT NULL,
    details            TEXT,
    changed_by_user_id BIGINT NOT NULL REFERENCES users(id),
    changed_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_history_equipment ON maintenance_history(equipment_id);

CREATE TABLE application_settings (
    setting_key   VARCHAR(50) PRIMARY KEY,
    setting_value VARCHAR(200) NOT NULL,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_requests_sla_due_open
    ON maintenance_requests(sla_due_at)
    WHERE status NOT IN ('COMPLETED', 'REJECTED', 'CANCELLED');
CREATE INDEX idx_requests_created_at_id
    ON maintenance_requests(created_at DESC, id DESC);
