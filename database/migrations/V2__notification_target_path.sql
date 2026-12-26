ALTER TABLE notifications
    ADD COLUMN IF NOT EXISTS target_path VARCHAR(300);
