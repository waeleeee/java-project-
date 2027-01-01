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
