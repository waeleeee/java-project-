package integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.MaintenanceRequest;
import enums.ImmediateResult;
import enums.PhotoStage;
import enums.RoleName;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.DiagnosisService;
import service.InterventionService;
import service.MaintenanceRequestService;
import service.RepairAssistant;
import service.RepairPhotoService;
import service.RepairReport;
import service.SolutionService;
import util.AccessDeniedException;
import util.NotFoundException;
import util.PhotoFile;

/** Finishing a repair, the knowledge it leaves, the advice given to the next technician and the photos. */
class RepairReportPostgresIT {
    private static final PhotoFile PHOTO = new PhotoFile(new byte[] {1}, new byte[] {2});
    private final InterventionService interventions = new InterventionService();
    private final RepairPhotoService photos = new RepairPhotoService();
    private final RepairAssistant assistant = new RepairAssistant();
    private Long manager;
    private Long technician;
    private Long otherTechnician;
    private Long employee;
    private Long type;
    private Long machine;
    private Long request;
    private Long intervention;
    private String unique;

    @BeforeEach
    void fixture() throws SQLException {
        manager = TestDatabase.user("MANAGER");
        technician = TestDatabase.user("TECHNICIAN");
        otherTechnician = TestDatabase.user("TECHNICIAN");
        employee = TestDatabase.user("EMPLOYEE");
        type = TestDatabase.equipmentType(14);
        machine = TestDatabase.equipment("OPERATIONAL", type);
        request = TestDatabase.request(machine, employee, "APPROVED", "MEDIUM");
        intervention = TestDatabase.intervention(request, technician, manager, "IN_PROGRESS");
        unique = "Broken coupling " + machine;
    }

    private RepairReport report(String cause, String title, ImmediateResult result) {
        return new RepairReport(null, cause, title, "Stop the machine\nReplace the part", result, "Ran for one hour");
    }

    private static String status(Long intervention) throws SQLException {
        return TestDatabase.value("SELECT status FROM interventions WHERE id = ?", intervention);
    }

    private static long count(String sql, Object... parameters) throws SQLException {
        return TestDatabase.<Long>value(sql, parameters);
    }

    @Test
    void aRepairCannotBeFinishedWithoutAnExplanation() throws SQLException {
        assertThrows(IllegalArgumentException.class,
                () -> interventions.update(intervention, technician, "complete", 0, null, "Done"));
        List<RepairReport> incomplete = List.of(new RepairReport(null, null, null, null, null, null),
                new RepairReport(null, " ", "Replace it", "Steps", ImmediateResult.FULL, "Tested"),
                new RepairReport(null, unique, "", "Steps", ImmediateResult.FULL, "Tested"),
                new RepairReport(null, unique, "Replace it", " ", ImmediateResult.FULL, "Tested"),
                new RepairReport(null, unique, "Replace it", "Steps", null, "Tested"),
                new RepairReport(null, unique, "Replace it", "Steps", ImmediateResult.FULL, ""));
        for (RepairReport report : incomplete) {
            assertThrows(IllegalArgumentException.class, () -> interventions.finish(intervention, report, technician));
        }
        assertEquals("IN_PROGRESS", status(intervention));
        assertEquals(0, count("SELECT COUNT(*) FROM solutions WHERE equipment_type_id = ?", type));
        assertEquals(0, count("SELECT COUNT(*) FROM causes WHERE name = ?", unique), "nothing is half saved");
        assertThrows(AccessDeniedException.class, () -> interventions.finish(intervention,
                report(unique, "Replace it", ImmediateResult.FULL), otherTechnician));
    }

    @Test
    void theExplanationBecomesKnowledgeAndFinishesTheWork() throws SQLException {
        interventions.finish(intervention, report(unique, "Replace the coupling", ImmediateResult.FULL), technician);
        assertEquals("COMPLETED", status(intervention));
        assertEquals("DRAFT", TestDatabase.value("SELECT status FROM solutions WHERE equipment_type_id = ?", type));
        assertEquals("CONFIRMED", TestDatabase.value(
                "SELECT status FROM cause_hypotheses WHERE maintenance_request_id = ? AND primary_cause", request));
        assertEquals("Replace the coupling (" + unique + "). Solved: Ran for one hour",
                TestDatabase.value("SELECT work_performed FROM interventions WHERE id = ?", intervention));
        assertEquals(1, count("SELECT COUNT(*) FROM repair_attempts WHERE intervention_id = ? "
                + "AND observation_ends_on IS NOT NULL", intervention));
        assertNull(TestDatabase.value("SELECT MAX(outcome) FROM outcome_decisions d JOIN repair_attempts a "
                + "ON a.id = d.repair_attempt_id WHERE a.intervention_id = ?", intervention), "not yet a proven success");
        assertTrue(count("SELECT COUNT(*) FROM notifications WHERE target_path = ? AND title = 'Repair explained'",
                "/interventions/view?id=" + intervention) > 0);
    }

    @Test
    void aRepairThatDidNotHelpIsKeptButConfirmsNoCause() throws SQLException {
        interventions.finish(intervention, report(unique, "Tighten it", ImmediateResult.NONE), technician);
        assertEquals("COMPLETED", status(intervention));
        assertEquals(0, count("SELECT COUNT(*) FROM cause_hypotheses WHERE maintenance_request_id = ? "
                + "AND status = 'CONFIRMED'", request));
    }

    @Test
    void aMachineWithoutATypeOnlyNeedsADescription() throws SQLException {
        Long plain = TestDatabase.equipment("OPERATIONAL");
        Long work = TestDatabase.intervention(TestDatabase.request(plain, employee, "APPROVED", "LOW"), technician,
                manager, "IN_PROGRESS");
        assertThrows(IllegalArgumentException.class, () -> interventions.finish(work,
                new RepairReport(null, null, null, " ", null, null), technician));
        interventions.finish(work, new RepairReport(null, null, null, "Replaced the main fuse", null, null), technician);
        assertEquals("Replaced the main fuse",
                TestDatabase.value("SELECT work_performed FROM interventions WHERE id = ?", work));
    }

    @Test
    void theNextTechnicianIsToldWhatWorkedBefore() throws SQLException {
        TestDatabase.update("UPDATE maintenance_requests SET title = 'Loud knocking', description = 'Knocking at start' "
                + "WHERE id = ?", request);
        interventions.finish(intervention, report(unique, "Replace the coupling", ImmediateResult.FULL), technician);
        Long solution = TestDatabase.value("SELECT id FROM solutions WHERE equipment_type_id = ?", type);
        new SolutionService().publish(solution, manager, RoleName.MANAGER);

        Long next = TestDatabase.request(machine, employee, "APPROVED", "HIGH");
        TestDatabase.update("UPDATE maintenance_requests SET title = 'Machine is knocking', description = 'Since monday' "
                + "WHERE id = ?", next);
        Long work = TestDatabase.intervention(next, otherTechnician, manager, "IN_PROGRESS");
        MaintenanceRequest problem = new MaintenanceRequestService().get(next, manager, RoleName.MANAGER);
        RepairAssistant.Advice advice = assistant.advise(problem, null, otherTechnician, RoleName.TECHNICIAN);

        assertEquals(1, advice.getCaseCount());
        assertFalse(advice.isFromSymptoms());
        RepairAssistant.Option option = advice.getOptions().get(0);
        assertEquals(unique, option.getCause().getName());
        assertEquals("Possible", option.getConfidence(), "one case is an idea, not a certainty");
        assertEquals("Replace the coupling", option.getFix().getSolution().getTitle());
        assertEquals(List.of("Stop the machine", "Replace the part"), option.getSteps());
        assertTrue(advice.getMemories().get(0).isSameMachine());

        // The same repair does not help this time: the assistant remembers it.
        assertNull(option.getWarning());
        interventions.finish(work, new RepairReport(solution, null, null, null, ImmediateResult.NONE, "Still knocking"),
                otherTechnician);
        next = TestDatabase.request(machine, employee, "APPROVED", "HIGH");
        TestDatabase.update("UPDATE maintenance_requests SET title = 'Knocking again', description = 'Same noise' "
                + "WHERE id = ?", next);
        TestDatabase.intervention(next, otherTechnician, manager, "IN_PROGRESS");
        problem = new MaintenanceRequestService().get(next, manager, RoleName.MANAGER);
        assertTrue(assistant.advise(problem, null, otherTechnician, RoleName.TECHNICIAN).getOptions().get(0)
                .getWarning().contains("did not last on this machine"));

        TestDatabase.update("UPDATE maintenance_requests SET title = 'Paint peels', description = 'Door' WHERE id = ?", next);
        problem = new MaintenanceRequestService().get(next, manager, RoleName.MANAGER);
        assertTrue(assistant.advise(problem, null, otherTechnician, RoleName.TECHNICIAN).getOptions().isEmpty(),
                "an unrelated problem gets no invented answer");
        assertEquals(unique, assistant.advise(problem, "strong knocking", otherTechnician, RoleName.TECHNICIAN)
                .getOptions().get(0).getCause().getName());
    }

    @Test
    void oneAnswerChangesOneSymptom() throws SQLException {
        DiagnosisService diagnosis = new DiagnosisService();
        Long first = TestDatabase.named("symptoms", "phenomenon");
        Long second = TestDatabase.named("symptoms", "phenomenon");
        diagnosis.saveObservation(request, first, true, technician);
        diagnosis.saveObservation(request, second, false, technician);
        diagnosis.saveObservation(request, first, false, technician);
        assertEquals(2, count("SELECT COUNT(*) FROM symptom_observations WHERE maintenance_request_id = ? "
                + "AND NOT present", request));
        assertThrows(AccessDeniedException.class,
                () -> diagnosis.saveObservation(request, first, true, otherTechnician));
    }

    @Test
    void onlyTheAssignedTechnicianChangesThePhotosOfOpenWork() throws SQLException {
        photos.add(intervention, PhotoStage.BEFORE, " Worn part ", List.of(PHOTO, PHOTO), technician);
        var saved = photos.of(intervention);
        assertEquals(2, saved.size());
        assertEquals("Worn part", saved.get(0).getCaption());
        assertEquals(2, photos.image(saved.get(0).getId(), true)[0]);
        assertEquals(1, photos.image(saved.get(0).getId(), false)[0]);
        assertThrows(AccessDeniedException.class,
                () -> photos.add(intervention, PhotoStage.AFTER, null, List.of(PHOTO), otherTechnician));
        assertThrows(AccessDeniedException.class, () -> photos.remove(saved.get(0).getId(), otherTechnician));
        assertThrows(IllegalArgumentException.class,
                () -> photos.add(intervention, PhotoStage.AFTER, null, List.of(), technician));
        List<PhotoFile> tooMany = new ArrayList<>(java.util.Collections.nCopies(11, PHOTO));
        assertThrows(IllegalArgumentException.class,
                () -> photos.add(intervention, PhotoStage.AFTER, null, tooMany, technician));
        assertEquals(intervention, photos.remove(saved.get(0).getId(), technician));
        assertThrows(NotFoundException.class, () -> photos.image(saved.get(0).getId(), false));

        interventions.finish(intervention, report(unique, "Replace the coupling", ImmediateResult.FULL), technician);
        assertThrows(IllegalArgumentException.class, () -> photos.remove(saved.get(1).getId(), technician));
        assertEquals(1, photos.of(intervention).size());
    }
}
