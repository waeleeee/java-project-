-- Photos taken by the technician during the work. They stay with the intervention and illustrate the knowledge base.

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
