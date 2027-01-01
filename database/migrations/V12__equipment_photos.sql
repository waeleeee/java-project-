-- One photo per machine. Kept in the database so that a normal backup contains everything.

CREATE TABLE equipment_photos (
    equipment_id BIGINT PRIMARY KEY REFERENCES equipment(id) ON DELETE CASCADE,
    image        BYTEA NOT NULL,
    thumbnail    BYTEA NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Empty when the machine has no photo. It also changes the address of the picture, so browsers never show an old one.
ALTER TABLE equipment ADD COLUMN photo_updated_at TIMESTAMP;
