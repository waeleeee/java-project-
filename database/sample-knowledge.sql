-- SIMULATED knowledge for demonstrations. Run AFTER sample-data.sql:
--   psql -d maintenix -f database/sample-knowledge.sql
-- Every case below was invented to show how the module behaves; none of it was observed on real machines.

INSERT INTO equipment_types (id, name, observation_days) VALUES
 (1,'Air compressor',14),(2,'Belt conveyor',10),(3,'Air conditioning unit',21),(4,'Generator',30),
 (5,'Forklift',14),(6,'Printer',7);

INSERT INTO equipment (id, name, description, serial_number, status, location, purchase_date, required_specialty) VALUES
 (7,'Air Compressor B','Paint shop compressor 10 bar','CMP-011','OPERATIONAL','Paint shop','2019-05-14','Mechanical'),
 (8,'Air Compressor C','Assembly line compressor 8 bar','CMP-012','OPERATIONAL','Workshop 1','2020-10-02','Mechanical'),
 (9,'Conveyor Line B','Shipping conveyor','CNV-B-002','OPERATIONAL','Warehouse','2022-01-20','Mechanical');
UPDATE equipment SET equipment_type_id = CASE
    WHEN id IN (5,7,8) THEN 1 WHEN id IN (1,9) THEN 2 WHEN id = 2 THEN 3 WHEN id = 4 THEN 4 WHEN id = 6 THEN 5 ELSE 6 END;

INSERT INTO expert_qualifications (user_id, equipment_type_id) VALUES (4,1),(3,1),(4,2),(3,3);

INSERT INTO symptoms (id, name, phenomenon) VALUES
 (1,'Pressure drops during use','Pressure loss'),
 (2,'Hissing near the outlet','Air leak'),
 (3,'Air felt by hand at the outlet joint','Air leak'),
 (4,'Motor starts and stops too often','Frequent cycling'),
 (5,'Motor does not restart at low pressure','Restart failure'),
 (6,'Pressure builds up slowly','Slow build-up'),
 (7,'Intake filter indicator is red','Blocked intake'),
 (8,'Oil mist in the delivered air','Oil passing'),
 (9,'Grinding noise','Mechanical noise'),
 (10,'Motor housing is hot','Overheating'),
 (11,'Belt slips under load','Belt slip'),
 (12,'Belt drifts to one side','Belt drift'),
 (13,'Air is not cold','Weak cooling'),
 (14,'Ice on the refrigerant pipe','Icing');

INSERT INTO causes (id, name, description) VALUES
 (1,'Worn outlet gasket','The seal between the cylinder head and the outlet no longer holds the pressure'),
 (2,'Faulty pressure switch','The switch reads or transmits the wrong pressure'),
 (3,'Clogged intake filter','Dust restricts the incoming air'),
 (4,'Worn piston rings','Air and oil pass around the piston'),
 (5,'Worn motor bearing',NULL),
 (6,'Belt tension too low',NULL),
 (7,'Misaligned roller',NULL),
 (8,'Low refrigerant','Usually the consequence of a leak'),
 (9,'Dirty condenser coil',NULL);

INSERT INTO solutions (id, equipment_type_id, cause_id, title, steps, status, created_by_id) VALUES
 (1,1,1,'Replace the outlet gasket',E'1. Lock out the power and release the pressure.\n2. Remove the outlet flange.\n3. Clean both faces.\n4. Fit a new gasket and tighten in a cross pattern.\n5. Hold 7 bar for 30 minutes.','PUBLISHED',4),
 (2,1,1,'Tighten the outlet flange',E'1. Lock out the power and release the pressure.\n2. Tighten the flange bolts to the specified torque.\n3. Hold 7 bar for 30 minutes.','PUBLISHED',3),
 (3,1,2,'Replace the pressure switch',E'1. Lock out the power.\n2. Replace the switch.\n3. Set the cut-in and cut-out pressures.\n4. Check three complete cycles.','PUBLISHED',3),
 (4,1,3,'Replace the intake filter',E'1. Stop the compressor.\n2. Replace the filter element.\n3. Measure the time needed to reach 7 bar.','PUBLISHED',4),
 (5,1,4,'Replace the piston rings',E'1. Lock out the power and release the pressure.\n2. Remove the cylinder head.\n3. Replace the rings and check the cylinder wall.\n4. Measure the oil carried in the air.','PUBLISHED',4),
 (6,2,5,'Replace the motor bearing',E'1. Lock out the power.\n2. Extract the old bearing.\n3. Press in the new one and grease it.\n4. Check noise and temperature after one hour.','PUBLISHED',4),
 (7,2,6,'Restore the belt tension',E'1. Lock out the power.\n2. Adjust the tensioner to the marked value.\n3. Run at full load for 15 minutes.','PUBLISHED',4),
 (8,2,7,'Realign the roller',E'1. Lock out the power.\n2. Align the roller with the frame.\n3. Check the belt position after 20 turns.','PUBLISHED',4),
 (9,3,9,'Clean the condenser coil',E'1. Lock out the power.\n2. Clean the coil with a soft brush and water.\n3. Measure the outlet temperature.','PUBLISHED',3),
 (10,3,8,'Recharge the refrigerant',E'1. Measure the pressure.\n2. Recharge to the nominal value.\n3. Measure the outlet temperature.','PUBLISHED',3),
 (11,1,1,'Fit a reinforced outlet gasket',E'1. Lock out the power and release the pressure.\n2. Clean both faces.\n3. Fit the reinforced gasket.\n4. Hold 7 bar for 30 minutes.','DRAFT',4);

INSERT INTO expert_reviews (solution_id, reviewer_id, stance, reason) VALUES
 (1,3,'SUPPORTS','This is the procedure recommended by the manufacturer.'),
 (2,4,'OPPOSES','Tightening only delays the leak when the gasket is already worn.');

-- Creates one solved request with its intervention, symptoms, confirmed cause and repair.
-- outcome: CONFIRMED (requester), MEASURED (manager), REPORTED (technician check), or NULL when nobody confirmed it.
CREATE FUNCTION pg_temp.demo_repair(days_ago INT, machine BIGINT, technician BIGINT, requester BIGINT, problem TEXT,
    confirmed_cause BIGINT, used_solution BIGINT, present BIGINT[], absent BIGINT[], result TEXT, outcome TEXT)
RETURNS BIGINT LANGUAGE plpgsql AS $$
DECLARE
    opened TIMESTAMP := CURRENT_DATE - days_ago + TIME '08:30';
    closed TIMESTAMP := CURRENT_DATE - days_ago + TIME '15:00';
    period INT := (SELECT t.observation_days FROM equipment e JOIN equipment_types t ON t.id = e.equipment_type_id
                   WHERE e.id = machine);
    request BIGINT;
    intervention BIGINT;
    attempt BIGINT;
    feedback BIGINT;
BEGIN
    INSERT INTO maintenance_requests(title, description, equipment_id, requester_id, priority, status,
        assigned_technician_id, sla_due_at, created_at, updated_at)
    VALUES (problem, problem || ' (simulated case).', machine, requester, 'MEDIUM', 'COMPLETED', technician,
        opened + INTERVAL '72 hours', opened, closed) RETURNING id INTO request;
    INSERT INTO interventions(maintenance_request_id, technician_id, assigned_by_id, priority, work_performed,
        progress_percent, scheduled_date, planned_end_date, start_date, completion_date, status, created_at, updated_at)
    VALUES (request, technician, 2, 'MEDIUM', (SELECT title FROM solutions WHERE id = used_solution), 100,
        opened + INTERVAL '3 hours', opened + INTERVAL '5 hours', opened + INTERVAL '3 hours', closed, 'COMPLETED',
        opened, closed) RETURNING id INTO intervention;
    INSERT INTO maintenance_history(equipment_id, intervention_id, action, details, changed_by_user_id, changed_at)
    VALUES (machine, intervention, 'Intervention completed', problem, technician, closed);
    INSERT INTO symptom_observations(maintenance_request_id, symptom_id, present, observed_by_id)
        SELECT request, s, TRUE, technician FROM unnest(present) s
        UNION ALL SELECT request, s, FALSE, technician FROM unnest(absent) s;
    INSERT INTO cause_hypotheses(maintenance_request_id, cause_id, status, check_performed, primary_cause,
        suggested_by_id, decided_by_id, decided_at)
    VALUES (request, confirmed_cause, 'CONFIRMED', 'Confirmed by inspection', TRUE, technician, technician, closed);
    INSERT INTO repair_attempts(intervention_id, solution_id, immediate_result, check_performed, performed_by_id,
        observation_ends_on, created_at)
    VALUES (intervention, used_solution, result, 'Tested at full load after the repair', technician,
        closed::date + period, closed) RETURNING id INTO attempt;

    IF outcome = 'REPORTED' THEN
        INSERT INTO outcome_decisions(repair_attempt_id, outcome, basis, decided_by_id, decided_at, reason)
        VALUES (attempt, CASE result WHEN 'NONE' THEN 'FAILED' ELSE 'PARTIAL_SUCCESS' END, 'TECHNICIAN_CHECK',
            technician, closed, 'Tested at full load after the repair');
    ELSIF outcome IS NOT NULL THEN
        INSERT INTO outcome_feedback(repair_attempt_id, type, given_by_id, observed_on, details)
        VALUES (attempt, CASE outcome WHEN 'MEASURED' THEN 'OBJECTIVE_CHECK' ELSE 'EMPLOYEE_CONFIRMATION' END,
            CASE outcome WHEN 'MEASURED' THEN 2 ELSE requester END, closed::date + period,
            CASE outcome WHEN 'MEASURED' THEN 'Measured at nominal value' ELSE 'The problem did not come back' END)
        RETURNING id INTO feedback;
        INSERT INTO outcome_decisions(repair_attempt_id, outcome, basis, supporting_feedback_id, decided_by_id,
            decided_at, reason)
        SELECT attempt, 'FULL_SUCCESS', f.type, f.id, f.given_by_id, closed + period * INTERVAL '1 day', f.details
        FROM outcome_feedback f WHERE f.id = feedback;
    END IF;
    RETURN request;
END $$;

-- Links a later request to an earlier repair and, unless it is still pending, records the ruling.
CREATE FUNCTION pg_temp.demo_return(repaired_request BIGINT, later_request BIGINT, ruling TEXT, judge BIGINT)
RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE
    attempt repair_attempts%ROWTYPE;
    happened DATE := (SELECT created_at::date FROM maintenance_requests WHERE id = later_request);
    recurrence BIGINT;
BEGIN
    SELECT a.* INTO attempt FROM repair_attempts a JOIN interventions i ON i.id = a.intervention_id
    WHERE i.maintenance_request_id = repaired_request;
    INSERT INTO recurrences(repair_attempt_id, new_request_id, occurred_on, reported_by_id, assessment, assessed_by_id,
        assessed_at, reason)
    SELECT attempt.id, later_request, happened, r.requester_id, ruling,
        CASE WHEN ruling <> 'PENDING' THEN judge END, CASE WHEN ruling <> 'PENDING' THEN happened + TIME '16:00' END,
        CASE WHEN ruling <> 'PENDING' THEN 'Inspected on site' END
    FROM maintenance_requests r WHERE r.id = later_request RETURNING id INTO recurrence;
    IF ruling = 'SAME_FAULT' AND happened <= attempt.observation_ends_on THEN
        INSERT INTO outcome_decisions(repair_attempt_id, outcome, basis, supporting_recurrence_id, decided_by_id,
            decided_at, reason)
        VALUES (attempt.id, 'PROBLEM_RETURNED', 'RULING', recurrence, judge, happened + TIME '16:00', 'Inspected on site');
    END IF;
END $$;

DO $$
DECLARE
    first_repair BIGINT;
    later BIGINT;
BEGIN
    -- Compressors: worn outlet gasket
    PERFORM pg_temp.demo_repair(330,5,4,6,'Compressor loses pressure',1,1,'{1,2,3}','{8}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(301,7,4,5,'Paint guns lose pressure',1,1,'{1,2}','{5,8}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(262,8,3,7,'Air tools are weak',1,1,'{1,3,4}','{7}','FULL','MEASURED');
    PERFORM pg_temp.demo_repair(214,5,3,6,'Pressure falls at noon',1,2,'{1,2}','{7,8}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(189,7,3,5,'Hissing compressor',1,2,'{1,2,3,4}','{8}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(171,8,4,7,'Pressure drop on the assembly line',1,1,'{1,2,3}','{}','FULL','CONFIRMED');
    first_repair := pg_temp.demo_repair(150,5,3,6,'Compressor leaks air',1,2,'{1,2,3}','{7,8}','FULL',NULL);
    later := pg_temp.demo_repair(144,5,4,6,'Returned: compressor leaks air',1,1,'{1,2,3}','{}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_return(first_repair, later, 'SAME_FAULT', 2);
    first_repair := pg_temp.demo_repair(118,7,3,5,'Air leak in the paint shop',1,2,'{1,2}','{8}','FULL',NULL);
    later := pg_temp.demo_repair(109,7,4,5,'Returned: air leak in the paint shop',1,1,'{1,2}','{}','FULL','MEASURED');
    PERFORM pg_temp.demo_return(first_repair, later, 'SAME_FAULT', 4);
    PERFORM pg_temp.demo_repair(97,8,3,7,'Compressor hisses after start',1,2,'{2,3}','{5}','NONE','REPORTED');
    PERFORM pg_temp.demo_repair(92,8,4,7,'Pressure is unstable',1,1,'{1,2,4}','{7,8}','PARTIAL','REPORTED');

    -- Compressors: faulty pressure switch
    PERFORM pg_temp.demo_repair(318,8,3,7,'Compressor does not restart',2,3,'{1,5}','{2,3}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(240,5,3,6,'Compressor cycles all day',2,3,'{4,5}','{2}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(166,7,4,5,'No air in the morning',2,3,'{1,5}','{2,7}','FULL','MEASURED');
    PERFORM pg_temp.demo_repair(83,8,3,7,'Compressor stops too early',2,3,'{1,4,5}','{2,3,8}','FULL','CONFIRMED');

    -- Compressors: clogged intake filter
    PERFORM pg_temp.demo_repair(295,7,4,5,'Compressor is slow',3,4,'{6,7}','{2}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(228,7,3,5,'Slow pressure after the weekend',3,4,'{1,6,7}','{2,8}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(158,7,4,5,'Paint shop waits for pressure',3,4,'{6,7}','{5}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(88,5,4,6,'Compressor runs without stopping',3,4,'{1,6,7}','{2,3}','PARTIAL','REPORTED');
    PERFORM pg_temp.demo_repair(51,7,3,5,'Slow compressor again',3,4,'{6,7}','{2,8}','FULL','CONFIRMED');

    -- Compressors: worn piston rings
    PERFORM pg_temp.demo_repair(276,5,4,6,'Oil in the air line',4,5,'{1,6,8}','{2,7}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(201,8,4,7,'Oily air on the assembly line',4,5,'{6,8}','{3}','FULL','MEASURED');
    PERFORM pg_temp.demo_repair(76,5,4,6,'Weak compressor with oil mist',4,5,'{1,8}','{2,7}','NONE','REPORTED');

    -- Conveyors
    PERFORM pg_temp.demo_repair(284,1,4,5,'Conveyor grinds',5,6,'{9,10}','{11}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(219,9,4,7,'Noise on the shipping line',5,6,'{9}','{12}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(134,1,4,5,'Hot conveyor motor',5,6,'{9,10}','{}','FULL','MEASURED');
    PERFORM pg_temp.demo_repair(253,9,4,7,'Parcels stop on the belt',6,7,'{11}','{9,12}','FULL','CONFIRMED');
    first_repair := pg_temp.demo_repair(181,1,4,5,'Belt slips with heavy loads',6,7,'{11}','{9}','FULL','CONFIRMED');
    later := pg_temp.demo_repair(127,1,4,5,'Returned: belt slips with heavy loads',6,7,'{11,10}','{9}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_return(first_repair, later, 'SAME_FAULT', 2);
    PERFORM pg_temp.demo_repair(102,9,4,7,'Belt stops under load',6,7,'{11}','{12}','PARTIAL','REPORTED');
    PERFORM pg_temp.demo_repair(236,1,4,5,'Belt touches the frame',7,8,'{12}','{11}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(69,9,4,7,'Belt moves to the left',7,8,'{12,9}','{11}','FULL','CONFIRMED');

    -- Air conditioning: too few cases to rank causes
    PERFORM pg_temp.demo_repair(205,2,3,6,'Offices are warm',9,9,'{13}','{14}','FULL','CONFIRMED');
    PERFORM pg_temp.demo_repair(140,2,3,5,'Meeting rooms are hot',8,10,'{13,14}','{}','PARTIAL','REPORTED');
    PERFORM pg_temp.demo_repair(60,2,3,6,'Warm air in the corridor',8,10,'{13,14}','{}','PARTIAL','REPORTED');

    -- Work still waiting: nobody confirmed the first repair; the second is disputed; the third is under observation.
    PERFORM pg_temp.demo_repair(24,8,3,7,'Air leak near the filling station',1,1,'{1,3}','{8}','FULL',NULL);
    first_repair := pg_temp.demo_repair(9,7,3,5,'Paint guns spray unevenly',1,1,'{1,2}','{7}','FULL',NULL);
    INSERT INTO maintenance_requests(title, description, equipment_id, requester_id, priority, status, sla_due_at, created_at)
    VALUES ('Returned: paint guns spray unevenly', 'The pressure drops again since yesterday, with the same whistle.',
        7, 5, 'MEDIUM', 'NEW', CURRENT_TIMESTAMP + INTERVAL '48 hours', CURRENT_TIMESTAMP - INTERVAL '1 day')
    RETURNING id INTO later;
    PERFORM pg_temp.demo_return(first_repair, later, 'PENDING', NULL);
    PERFORM pg_temp.demo_repair(4,9,4,7,'Shipping belt slips',6,7,'{11}','{9}','FULL',NULL);
END $$;

-- The open compressor request of sample-data.sql, ready for a live demonstration by tech2.
INSERT INTO symptom_observations (maintenance_request_id, symptom_id, present, observed_by_id) VALUES (5,1,TRUE,6);

SELECT setval(pg_get_serial_sequence(t,'id'), (xpath('/row/m/text()',
    query_to_xml('SELECT MAX(id) AS m FROM ' || t, FALSE, TRUE, '')))[1]::text::bigint)
FROM unnest(ARRAY['equipment_types','equipment','symptoms','causes','solutions']) t;
