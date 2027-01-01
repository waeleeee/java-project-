-- Shared vocabulary of the knowledge module: what machines are, what goes wrong, why, and how it is fixed.

CREATE TABLE equipment_types (
    id               BIGSERIAL PRIMARY KEY,
    name             VARCHAR(100) NOT NULL UNIQUE,
    observation_days INTEGER NOT NULL DEFAULT 14 CHECK (observation_days BETWEEN 1 AND 365),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE equipment ADD COLUMN equipment_type_id BIGINT REFERENCES equipment_types(id);
CREATE INDEX idx_equipment_type ON equipment(equipment_type_id);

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
