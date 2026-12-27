-- MAINTENIX DEMO DATA (local development only).  Run AFTER schema.sql:
--   psql -d maintenix -f database/sample-data.sql
-- All demo accounts share the demo password  Password123!  (BCrypt hash below).
-- Change or delete these accounts before any real use.
-- Optimistic-lock versions use schema defaults; login_attempts intentionally starts empty.

INSERT INTO roles (name, description) VALUES
 ('ADMIN','Full access'),('MANAGER','Validates, prioritizes, assigns and schedules'),
 ('TECHNICIAN','Performs interventions'),('EMPLOYEE','Creates and tracks requests');

INSERT INTO users (id, username, email, password, first_name, last_name, role, specialty, available) VALUES
 (1,'admin','admin@maintenix.local','$2a$10$Cw80qEP7ntEqFmNQbg6WneMHpgb/xUdDgtNCguNi3Ngt3atlOCqN.','Amira','Ben Salah','ADMIN',NULL,TRUE),
 (2,'manager','manager@maintenix.local','$2a$10$Cw80qEP7ntEqFmNQbg6WneMHpgb/xUdDgtNCguNi3Ngt3atlOCqN.','Karim','Trabelsi','MANAGER',NULL,TRUE),
 (3,'tech1','tech1@maintenix.local','$2a$10$Cw80qEP7ntEqFmNQbg6WneMHpgb/xUdDgtNCguNi3Ngt3atlOCqN.','Slim','Gharbi','TECHNICIAN','Electrical & HVAC',TRUE),
 (4,'tech2','tech2@maintenix.local','$2a$10$Cw80qEP7ntEqFmNQbg6WneMHpgb/xUdDgtNCguNi3Ngt3atlOCqN.','Nour','Jlassi','TECHNICIAN','Mechanical',TRUE),
 (5,'employee1','employee1@maintenix.local','$2a$10$Cw80qEP7ntEqFmNQbg6WneMHpgb/xUdDgtNCguNi3Ngt3atlOCqN.','Sana','Mejri','EMPLOYEE',NULL,TRUE),
 (6,'employee2','employee2@maintenix.local','$2a$10$Cw80qEP7ntEqFmNQbg6WneMHpgb/xUdDgtNCguNi3Ngt3atlOCqN.','Yassine','Hamdi','EMPLOYEE',NULL,TRUE),
 (7,'employee3','employee3@maintenix.local','$2a$10$Cw80qEP7ntEqFmNQbg6WneMHpgb/xUdDgtNCguNi3Ngt3atlOCqN.','Rim','Dridi','EMPLOYEE',NULL,TRUE);

INSERT INTO equipment (id, name, description, serial_number, status, location, purchase_date, required_specialty) VALUES
 (1,'Conveyor Line A','Main packaging conveyor','CNV-A-001','OPERATIONAL','Workshop 1','2021-03-15','Mechanical'),
 (2,'HVAC Unit 2','Rooftop air-conditioning unit','HVAC-002','OPERATIONAL','Building B roof','2020-06-01','Electrical & HVAC'),
 (3,'Office Printer HP','Floor 2 shared printer','PRN-HP-203','OPERATIONAL','Office floor 2','2022-09-10','Electrical'),
 (4,'Backup Generator','Diesel generator 60kVA','GEN-060','OPERATIONAL','Technical room','2019-11-20','Electrical'),
 (5,'Air Compressor','Workshop compressor 10 bar','CMP-010','UNDER_MAINTENANCE','Workshop 2','2018-02-05','Mechanical'),
 (6,'Forklift F-12','Electric forklift 2.5t','FLT-F12','OPERATIONAL','Warehouse','2021-12-01','Mechanical');

INSERT INTO preventive_maintenance_plans
    (id, name, equipment_id, created_by_id, frequency_days, estimated_duration_minutes, next_due_date, active)
VALUES
    (1, 'Backup generator monthly inspection', 4, 1, 30, 90, CURRENT_DATE + 30, TRUE);

INSERT INTO preventive_plan_checklist_items (plan_id, position, item_text) VALUES
    (1, 1, 'Inspect oil and coolant levels'),
    (1, 2, 'Check battery and electrical connections'),
    (1, 3, 'Record operating hours and test start-up');

INSERT INTO maintenance_requests (id, title, description, equipment_id, requester_id, priority, status, assigned_technician_id, version, sla_due_at) VALUES
 (1,'Conveyor belt noise','Loud grinding noise from the belt motor since this morning.',1,5,'HIGH','NEW',NULL,0,CURRENT_TIMESTAMP + INTERVAL '24 hours'),
 (2,'Printer paper jam','Paper jams every time duplex printing is used.',3,6,'LOW','PENDING',NULL,0,CURRENT_TIMESTAMP + INTERVAL '7 days'),
 (3,'Air conditioning not cooling','Unit runs but the offices stay warm.',2,5,'MEDIUM','APPROVED',NULL,0,CURRENT_TIMESTAMP + INTERVAL '72 hours'),
 (4,'Generator oil leak','Oil visible under the generator after the last test.',4,7,'CRITICAL','ASSIGNED',3,0,CURRENT_TIMESTAMP + INTERVAL '4 hours'),
 (5,'Compressor pressure drop','Pressure drops below 6 bar after a few minutes.',5,6,'HIGH','IN_PROGRESS',4,0,CURRENT_TIMESTAMP + INTERVAL '24 hours'),
 (6,'Forklift brake check','Brake pedal feels soft.',6,7,'MEDIUM','COMPLETED',3,0,CURRENT_TIMESTAMP + INTERVAL '72 hours'),
 (7,'Broken lamp','Desk lamp flickers.',3,5,'LOW','REJECTED',NULL,0,CURRENT_TIMESTAMP + INTERVAL '7 days'),
 (8,'Server room fan noise','Fan noise louder than usual.',2,6,'MEDIUM','CANCELLED',NULL,0,CURRENT_TIMESTAMP + INTERVAL '72 hours');

-- Keep seeded intervention starts after their request creation timestamps.
UPDATE maintenance_requests
SET created_at = CASE id
        WHEN 5 THEN CURRENT_TIMESTAMP - INTERVAL '2 days'
        WHEN 6 THEN CURRENT_TIMESTAMP - INTERVAL '6 days'
    END,
    sla_due_at = CASE id
        WHEN 5 THEN CURRENT_TIMESTAMP - INTERVAL '1 day'
        WHEN 6 THEN CURRENT_TIMESTAMP - INTERVAL '3 days'
    END
WHERE id IN (5, 6);

INSERT INTO interventions (id, maintenance_request_id, technician_id, assigned_by_id, priority, work_performed, progress_percent, notes, scheduled_date, estimated_duration_minutes, planned_end_date, start_date, completion_date, status, version) VALUES
 (1,4,3,2,'CRITICAL',NULL,0,NULL,CURRENT_TIMESTAMP + INTERVAL '1 day',120,CURRENT_TIMESTAMP + INTERVAL '1 day 2 hours',NULL,NULL,'ASSIGNED',0),
 (2,5,4,2,'HIGH',NULL,40,'Checked the intake valve, waiting for a replacement gasket.',CURRENT_TIMESTAMP - INTERVAL '1 day',120,CURRENT_TIMESTAMP - INTERVAL '22 hours',CURRENT_TIMESTAMP - INTERVAL '1 day',NULL,'IN_PROGRESS',0),
 (3,6,3,2,'MEDIUM','Replaced brake fluid and bled the circuit; pedal firm after test.',100,NULL,CURRENT_TIMESTAMP - INTERVAL '5 days',120,CURRENT_TIMESTAMP - INTERVAL '4 days 22 hours',CURRENT_TIMESTAMP - INTERVAL '5 days',CURRENT_TIMESTAMP - INTERVAL '4 days','COMPLETED',0);

INSERT INTO application_settings (setting_key, setting_value) VALUES
 ('sla_hours_critical','4'),('sla_hours_high','24'),('sla_hours_medium','72'),('sla_hours_low','168');

INSERT INTO maintenance_history (equipment_id, intervention_id, action, details, changed_by_user_id) VALUES
 (5,2,'Intervention started','Compressor pressure drop',4),
 (6,3,'Technician assigned','Slim Gharbi for "Forklift brake check"',2),
 (6,3,'Intervention completed','Replaced brake fluid and bled the circuit; pedal firm after test.',3),
 (4,1,'Technician assigned','Slim Gharbi for "Generator oil leak"',2);

INSERT INTO notifications (user_id, title, message, target_path, is_read) VALUES
 (1,'New maintenance request','Sana Mejri reported: Conveyor belt noise (Conveyor Line A, HIGH)','/requests/view?id=1',FALSE),
 (2,'New maintenance request','Sana Mejri reported: Conveyor belt noise (Conveyor Line A, HIGH)','/requests/view?id=1',FALSE),
 (2,'New maintenance request','Yassine Hamdi reported: Printer paper jam (Office Printer HP, LOW)','/requests/view?id=2',FALSE),
 (3,'New intervention assigned','Generator oil leak on Backup Generator (CRITICAL)','/interventions/view?id=1',FALSE),
 (7,'Technician assigned','Your request "Generator oil leak" is assigned to Slim Gharbi.','/requests/view?id=4',FALSE),
 (6,'Work started','Work has started on "Compressor pressure drop".','/requests/view?id=5',TRUE);

-- keep the BIGSERIAL sequences in sync with the explicit ids above
SELECT setval(pg_get_serial_sequence('users','id'), (SELECT MAX(id) FROM users));
SELECT setval(pg_get_serial_sequence('equipment','id'), (SELECT MAX(id) FROM equipment));
SELECT setval(pg_get_serial_sequence('maintenance_requests','id'), (SELECT MAX(id) FROM maintenance_requests));
SELECT setval(pg_get_serial_sequence('interventions','id'), (SELECT MAX(id) FROM interventions));
SELECT setval(pg_get_serial_sequence('preventive_maintenance_plans','id'),
    (SELECT MAX(id) FROM preventive_maintenance_plans));
SELECT setval(pg_get_serial_sequence('preventive_plan_checklist_items','id'),
    (SELECT MAX(id) FROM preventive_plan_checklist_items));
