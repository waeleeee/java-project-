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
