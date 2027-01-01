-- MAINTENIX database schema (PostgreSQL 13+)
-- Usage:  createdb maintenix && psql -d maintenix -f database/schema.sql
-- The application does NOT create or alter tables (hibernate.hbm2ddl.auto=none).

DROP TABLE IF EXISTS expert_reviews CASCADE;
DROP TABLE IF EXISTS outcome_decisions CASCADE;
DROP TABLE IF EXISTS recurrences CASCADE;
DROP TABLE IF EXISTS outcome_feedback CASCADE;
DROP TABLE IF EXISTS repair_attempts CASCADE;
DROP TABLE IF EXISTS cause_hypotheses CASCADE;
DROP TABLE IF EXISTS symptom_observations CASCADE;
DROP TABLE IF EXISTS solutions CASCADE;
DROP TABLE IF EXISTS causes CASCADE;
DROP TABLE IF EXISTS symptoms CASCADE;
DROP TABLE IF EXISTS expert_qualifications CASCADE;
DROP TABLE IF EXISTS equipment_types CASCADE;
DROP TABLE IF EXISTS equipment_photos CASCADE;
DROP TABLE IF EXISTS intervention_photos CASCADE;
DROP FUNCTION IF EXISTS enforce_outcome_decision();
DROP FUNCTION IF EXISTS protect_evidence();
DROP FUNCTION IF EXISTS protect_attempt();
DROP FUNCTION IF EXISTS protect_used_solution();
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

CREATE TABLE equipment_types (
    id               BIGSERIAL PRIMARY KEY,
    name             VARCHAR(100) NOT NULL UNIQUE,
    observation_days INTEGER NOT NULL DEFAULT 14 CHECK (observation_days BETWEEN 1 AND 365),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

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
    equipment_type_id   BIGINT REFERENCES equipment_types(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    photo_updated_at    TIMESTAMP
);
CREATE INDEX idx_equipment_status ON equipment(status);
CREATE INDEX idx_equipment_type ON equipment(equipment_type_id);

CREATE TABLE equipment_photos (
    equipment_id BIGINT PRIMARY KEY REFERENCES equipment(id) ON DELETE CASCADE,
    image        BYTEA NOT NULL,
    thumbnail    BYTEA NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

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

-- ===== Knowledge management =====

-- Who may review solutions and settle disputes for a type of equipment.
CREATE TABLE expert_qualifications (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT NOT NULL REFERENCES users(id),
    equipment_type_id BIGINT NOT NULL REFERENCES equipment_types(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_expert_per_type UNIQUE (user_id, equipment_type_id)
);

-- Symptoms describing the same physical phenomenon share one vote in the diagnosis model.
CREATE TABLE symptoms (
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(150) NOT NULL UNIQUE,
    phenomenon VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE causes (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(150) NOT NULL UNIQUE,
    description VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE solutions (
    id                BIGSERIAL PRIMARY KEY,
    equipment_type_id BIGINT NOT NULL REFERENCES equipment_types(id),
    cause_id          BIGINT NOT NULL REFERENCES causes(id),
    title             VARCHAR(200) NOT NULL,
    steps             TEXT NOT NULL,
    status            VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','PUBLISHED','RETIRED')),
    replaces_id       BIGINT REFERENCES solutions(id),
    created_by_id     BIGINT NOT NULL REFERENCES users(id),
    version           INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_solution_not_replacing_itself CHECK (replaces_id IS NULL OR replaces_id <> id)
);
CREATE INDEX idx_solutions_type_cause ON solutions(equipment_type_id, cause_id);
CREATE UNIQUE INDEX uq_published_solution
    ON solutions(equipment_type_id, cause_id, lower(title)) WHERE status = 'PUBLISHED';

-- What was observed, suspected and tried while solving one maintenance request.

-- No row means "not checked"; it must never be read as "absent".
CREATE TABLE symptom_observations (
    id                     BIGSERIAL PRIMARY KEY,
    maintenance_request_id BIGINT NOT NULL REFERENCES maintenance_requests(id),
    symptom_id             BIGINT NOT NULL REFERENCES symptoms(id),
    present                BOOLEAN NOT NULL,
    observed_by_id         BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_observation_per_request UNIQUE (maintenance_request_id, symptom_id)
);

-- Several causes may be confirmed for one request; at most one of them is the primary cause.
CREATE TABLE cause_hypotheses (
    id                     BIGSERIAL PRIMARY KEY,
    maintenance_request_id BIGINT NOT NULL REFERENCES maintenance_requests(id),
    cause_id               BIGINT NOT NULL REFERENCES causes(id),
    status                 VARCHAR(20) NOT NULL DEFAULT 'SUSPECTED'
                           CHECK (status IN ('SUSPECTED','RULED_OUT','CONFIRMED')),
    check_performed        VARCHAR(500),
    primary_cause          BOOLEAN NOT NULL DEFAULT FALSE,
    suggested_by_id        BIGINT NOT NULL REFERENCES users(id),
    decided_by_id          BIGINT REFERENCES users(id),
    decided_at             TIMESTAMP,
    version                INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_cause_per_request UNIQUE (maintenance_request_id, cause_id),
    CONSTRAINT ck_primary_cause_is_confirmed CHECK (NOT primary_cause OR status = 'CONFIRMED'),
    CONSTRAINT ck_hypothesis_decision_is_justified CHECK (
        (status = 'SUSPECTED' AND decided_by_id IS NULL AND decided_at IS NULL)
        OR (status <> 'SUSPECTED' AND decided_by_id IS NOT NULL AND decided_at IS NOT NULL
            AND check_performed IS NOT NULL AND length(btrim(check_performed)) > 0))
);
CREATE UNIQUE INDEX uq_primary_cause_per_request
    ON cause_hypotheses(maintenance_request_id) WHERE primary_cause;
CREATE INDEX idx_hypotheses_cause ON cause_hypotheses(cause_id) WHERE status = 'CONFIRMED';

-- One fix tried during one intervention. Retrying the same fix in the same intervention is the same attempt.
CREATE TABLE repair_attempts (
    id                  BIGSERIAL PRIMARY KEY,
    intervention_id     BIGINT NOT NULL REFERENCES interventions(id),
    solution_id         BIGINT NOT NULL REFERENCES solutions(id),
    immediate_result    VARCHAR(20) NOT NULL CHECK (immediate_result IN ('FULL','PARTIAL','NONE','UNSURE')),
    check_performed     VARCHAR(500) NOT NULL CHECK (length(btrim(check_performed)) > 0),
    performed_by_id     BIGINT NOT NULL REFERENCES users(id),
    observation_ends_on DATE,            -- set when the intervention is completed
    follow_up_sent_at   TIMESTAMP,
    reminder_sent_at    TIMESTAMP,
    version             INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_attempt_per_intervention_solution UNIQUE (intervention_id, solution_id)
);
CREATE INDEX idx_attempts_solution ON repair_attempts(solution_id);
CREATE INDEX idx_attempts_follow_up ON repair_attempts(observation_ends_on) WHERE observation_ends_on IS NOT NULL;

-- Evidence lifecycle: feedback -> decision, recurrences, and expert opinions (kept apart from evidence).

CREATE TABLE outcome_feedback (
    id                BIGSERIAL PRIMARY KEY,
    repair_attempt_id BIGINT NOT NULL REFERENCES repair_attempts(id),
    type              VARCHAR(30) NOT NULL CHECK (type IN ('EMPLOYEE_CONFIRMATION','OBJECTIVE_CHECK')),
    given_by_id       BIGINT NOT NULL REFERENCES users(id),
    observed_on       DATE NOT NULL,
    details           VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_feedback_attempt UNIQUE (id, repair_attempt_id),
    CONSTRAINT ck_objective_check_has_measurement
        CHECK (type <> 'OBJECTIVE_CHECK' OR (details IS NOT NULL AND length(btrim(details)) > 0))
);
CREATE INDEX idx_feedback_attempt ON outcome_feedback(repair_attempt_id);

-- The problem came back. Counted in recurrence statistics whether or not it happened in the observation period.
CREATE TABLE recurrences (
    id                BIGSERIAL PRIMARY KEY,
    repair_attempt_id BIGINT NOT NULL REFERENCES repair_attempts(id),
    new_request_id    BIGINT NOT NULL REFERENCES maintenance_requests(id),
    occurred_on       DATE NOT NULL,
    reported_by_id    BIGINT NOT NULL REFERENCES users(id),
    assessment        VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                      CHECK (assessment IN ('PENDING','SAME_FAULT','DIFFERENT_FAULT','UNCLEAR')),
    assessed_by_id    BIGINT REFERENCES users(id),
    assessed_at       TIMESTAMP,
    reason            VARCHAR(1000),
    version           INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_recurrence_attempt UNIQUE (id, repair_attempt_id),
    CONSTRAINT uq_recurrence_per_new_request UNIQUE (repair_attempt_id, new_request_id),
    CONSTRAINT ck_recurrence_assessment_is_justified CHECK (
        (assessment = 'PENDING' AND assessed_by_id IS NULL AND assessed_at IS NULL)
        OR (assessment <> 'PENDING' AND assessed_by_id IS NOT NULL AND assessed_at IS NOT NULL
            AND reason IS NOT NULL AND length(btrim(reason)) > 0))
);
CREATE INDEX idx_recurrences_pending ON recurrences(created_at) WHERE assessment = 'PENDING';
CREATE INDEX idx_recurrences_new_request ON recurrences(new_request_id);

-- The accepted result of an attempt. Only the current row (superseded_at IS NULL) is ever counted as evidence.
CREATE TABLE outcome_decisions (
    id                       BIGSERIAL PRIMARY KEY,
    repair_attempt_id        BIGINT NOT NULL REFERENCES repair_attempts(id),
    outcome                  VARCHAR(20) NOT NULL
        CHECK (outcome IN ('FULL_SUCCESS','PARTIAL_SUCCESS','FAILED','PROBLEM_RETURNED','INCONCLUSIVE')),
    basis                    VARCHAR(30) NOT NULL
        CHECK (basis IN ('TECHNICIAN_CHECK','EMPLOYEE_CONFIRMATION','OBJECTIVE_CHECK','RULING')),
    supporting_feedback_id   BIGINT,
    supporting_recurrence_id BIGINT,
    decided_by_id            BIGINT NOT NULL REFERENCES users(id),
    decided_at               TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reason                   VARCHAR(1000),
    superseded_at            TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- The supporting record must belong to the same attempt.
    CONSTRAINT fk_decision_feedback FOREIGN KEY (supporting_feedback_id, repair_attempt_id)
        REFERENCES outcome_feedback(id, repair_attempt_id),
    CONSTRAINT fk_decision_recurrence FOREIGN KEY (supporting_recurrence_id, repair_attempt_id)
        REFERENCES recurrences(id, repair_attempt_id),
    CONSTRAINT ck_ruling_has_reason
        CHECK (basis <> 'RULING' OR (reason IS NOT NULL AND length(btrim(reason)) > 0))
);
CREATE UNIQUE INDEX uq_current_decision_per_attempt
    ON outcome_decisions(repair_attempt_id) WHERE superseded_at IS NULL;

-- Opinions. They only move the starting value of an estimate and have no link to outcomes.
CREATE TABLE expert_reviews (
    id            BIGSERIAL PRIMARY KEY,
    solution_id   BIGINT NOT NULL REFERENCES solutions(id),
    reviewer_id   BIGINT NOT NULL REFERENCES users(id),
    stance        VARCHAR(20) NOT NULL CHECK (stance IN ('SUPPORTS','NEUTRAL','OPPOSES')),
    reason        VARCHAR(1000) NOT NULL CHECK (length(btrim(reason)) > 0),
    superseded_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uq_current_review_per_expert
    ON expert_reviews(solution_id, reviewer_id) WHERE superseded_at IS NULL;

-- Backstop for service.OutcomeRules: these rules read other tables, which a CHECK constraint cannot do.
CREATE FUNCTION enforce_outcome_decision() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    attempt  repair_attempts%ROWTYPE;
    feedback outcome_feedback%ROWTYPE;
    returned recurrences%ROWTYPE;
    reported VARCHAR(20);
BEGIN
    SELECT * INTO attempt FROM repair_attempts WHERE id = NEW.repair_attempt_id FOR SHARE;
    IF attempt.observation_ends_on IS NULL THEN
        RAISE EXCEPTION 'knowledge rule: the intervention is not completed' USING ERRCODE = '23514';
    END IF;

    IF NEW.basis = 'TECHNICIAN_CHECK' THEN
        reported := CASE attempt.immediate_result WHEN 'NONE' THEN 'FAILED' WHEN 'PARTIAL' THEN 'PARTIAL_SUCCESS' END;
        IF NEW.outcome IS DISTINCT FROM reported THEN
            RAISE EXCEPTION 'knowledge rule: a technician check only establishes a reported failure or partial result'
                USING ERRCODE = '23514';
        END IF;
    ELSIF NEW.basis = 'RULING' THEN
        SELECT * INTO returned FROM recurrences WHERE id = NEW.supporting_recurrence_id;
        IF NOT FOUND OR NEW.decided_by_id = attempt.performed_by_id OR NEW.decided_by_id <> returned.assessed_by_id THEN
            RAISE EXCEPTION 'knowledge rule: a ruling needs a reported return and somebody other than the technician'
                USING ERRCODE = '23514';
        END IF;
        IF NEW.outcome NOT IN ('PROBLEM_RETURNED', 'INCONCLUSIVE', 'FULL_SUCCESS')
            OR (NEW.outcome = 'PROBLEM_RETURNED' AND returned.assessment <> 'SAME_FAULT')
            OR (NEW.outcome = 'INCONCLUSIVE' AND returned.assessment <> 'UNCLEAR')
            OR (NEW.outcome = 'FULL_SUCCESS' AND returned.assessment <> 'DIFFERENT_FAULT') THEN
            RAISE EXCEPTION 'knowledge rule: the outcome does not match the ruling' USING ERRCODE = '23514';
        END IF;
        IF NEW.outcome = 'PROBLEM_RETURNED' AND returned.occurred_on > attempt.observation_ends_on THEN
            RAISE EXCEPTION 'knowledge rule: a return after the observation period does not cancel a result'
                USING ERRCODE = '23514';
        END IF;
    ELSE
        SELECT * INTO feedback FROM outcome_feedback WHERE id = NEW.supporting_feedback_id;
        IF NOT FOUND OR NEW.outcome <> 'FULL_SUCCESS' OR feedback.type <> NEW.basis
            OR feedback.given_by_id = attempt.performed_by_id OR feedback.observed_on < attempt.observation_ends_on THEN
            RAISE EXCEPTION 'knowledge rule: full success needs independent feedback given after the observation period'
                USING ERRCODE = '23514';
        END IF;
    END IF;

    IF NEW.outcome = 'FULL_SUCCESS' AND (attempt.immediate_result NOT IN ('FULL', 'UNSURE')
        OR CURRENT_DATE < attempt.observation_ends_on) THEN
        RAISE EXCEPTION 'knowledge rule: full success needs a repair reported as solved and a finished observation period'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END
$$;
CREATE TRIGGER trg_outcome_decision_rules BEFORE INSERT ON outcome_decisions
    FOR EACH ROW EXECUTE FUNCTION enforce_outcome_decision();

-- Evidence is append-only: feedback never changes, and a decision can only be marked as superseded, once.
CREATE FUNCTION protect_evidence() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'UPDATE' AND TG_TABLE_NAME = 'outcome_decisions' THEN
        IF OLD.superseded_at IS NULL AND NEW.superseded_at IS NOT NULL
            AND (to_jsonb(NEW) - 'superseded_at' - 'updated_at') = (to_jsonb(OLD) - 'superseded_at' - 'updated_at') THEN
            RETURN NEW;
        END IF;
    END IF;
    RAISE EXCEPTION 'knowledge rule: recorded evidence cannot be changed or deleted' USING ERRCODE = '23514';
END
$$;
CREATE TRIGGER trg_feedback_append_only BEFORE UPDATE OR DELETE ON outcome_feedback
    FOR EACH ROW EXECUTE FUNCTION protect_evidence();
CREATE TRIGGER trg_decisions_append_only BEFORE UPDATE OR DELETE ON outcome_decisions
    FOR EACH ROW EXECUTE FUNCTION protect_evidence();

-- Once an intervention is completed, the facts a decision relies on are frozen (reminder dates may still change).
CREATE FUNCTION protect_attempt() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.observation_ends_on IS NULL THEN
        RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
    END IF;
    IF TG_OP = 'UPDATE'
        AND (to_jsonb(NEW) - 'follow_up_sent_at' - 'reminder_sent_at' - 'updated_at' - 'version')
          = (to_jsonb(OLD) - 'follow_up_sent_at' - 'reminder_sent_at' - 'updated_at' - 'version') THEN
        RETURN NEW;
    END IF;
    RAISE EXCEPTION 'knowledge rule: a completed repair attempt cannot be changed' USING ERRCODE = '23514';
END
$$;
CREATE TRIGGER trg_attempt_frozen BEFORE UPDATE OR DELETE ON repair_attempts
    FOR EACH ROW EXECUTE FUNCTION protect_attempt();

-- Evidence describes the exact steps that were followed, so a used solution is edited by creating a new version.
CREATE FUNCTION protect_used_solution() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF (NEW.title, NEW.steps, NEW.cause_id, NEW.equipment_type_id)
        IS DISTINCT FROM (OLD.title, OLD.steps, OLD.cause_id, OLD.equipment_type_id)
        AND EXISTS (SELECT 1 FROM repair_attempts WHERE solution_id = OLD.id) THEN
        RAISE EXCEPTION 'knowledge rule: a solution that was used must be changed through a new version'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END
$$;
CREATE TRIGGER trg_used_solution_frozen BEFORE UPDATE ON solutions
    FOR EACH ROW EXECUTE FUNCTION protect_used_solution();

-- Photos taken by the technician during the work.
CREATE TABLE intervention_photos (
    id              BIGSERIAL PRIMARY KEY,
    intervention_id BIGINT NOT NULL REFERENCES interventions(id),
    stage           VARCHAR(10) NOT NULL CHECK (stage IN ('BEFORE','DURING','AFTER')),
    caption         VARCHAR(200),
    image           BYTEA NOT NULL,
    thumbnail       BYTEA NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_intervention_photos ON intervention_photos(intervention_id);
