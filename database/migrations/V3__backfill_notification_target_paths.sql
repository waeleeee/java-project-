-- Add direct links to notifications created before target_path was included.
UPDATE notifications
SET target_path = '/requests/view?id=1',
    updated_at = CURRENT_TIMESTAMP
WHERE target_path IS NULL
  AND title = 'New maintenance request'
  AND message LIKE '%Conveyor belt noise%';

UPDATE notifications
SET target_path = '/requests/view?id=2',
    updated_at = CURRENT_TIMESTAMP
WHERE target_path IS NULL
  AND title = 'New maintenance request'
  AND message LIKE '%Printer paper jam%';

UPDATE notifications
SET target_path = '/interventions/view?id=1',
    updated_at = CURRENT_TIMESTAMP
WHERE target_path IS NULL
  AND title = 'New intervention assigned'
  AND message LIKE '%Generator oil leak%';

UPDATE notifications
SET target_path = '/requests/view?id=4',
    updated_at = CURRENT_TIMESTAMP
WHERE target_path IS NULL
  AND title = 'Technician assigned'
  AND message LIKE '%Generator oil leak%';

UPDATE notifications
SET target_path = '/requests/view?id=5',
    updated_at = CURRENT_TIMESTAMP
WHERE target_path IS NULL
  AND title = 'Work started'
  AND message LIKE '%Compressor pressure drop%';
