package integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import enums.HypothesisStatus;
import enums.ImmediateResult;
import enums.Priority;
import enums.RoleName;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.ApplicationSettingsService;
import service.DiagnosisService;
import service.KnowledgeSettings;
import service.MaintenanceRequestService;
import service.SolutionService;
import util.AccessDeniedException;

/** Recording symptoms and causes, and learning from earlier requests. */
class DiagnosisPostgresIT {
    private final DiagnosisService diagnosis = new DiagnosisService();
    private final ApplicationSettingsService settings = new ApplicationSettingsService();
    private Long manager;
    private Long technician;
    private Long employee;
    private Long machine;
    private Long leak;
    private Long bearing;
    private Long hissing;
    private Long noise;
    private Long request;

    @BeforeEach
    void fixture() throws SQLException {
        manager = TestDatabase.user("MANAGER");
        technician = TestDatabase.user("TECHNICIAN");
        employee = TestDatabase.user("EMPLOYEE");
        machine = TestDatabase.equipment("OPERATIONAL", TestDatabase.equipmentType(14));
        leak = TestDatabase.named("causes", null);
        bearing = TestDatabase.named("causes", null);
        hissing = TestDatabase.named("symptoms", "phenomenon");
        noise = TestDatabase.named("symptoms", "phenomenon");
        request = open();
    }

    @AfterEach
    void restoreSettings() {
        settings.updateKnowledge(KnowledgeSettings.DEFAULTS);
    }

    private Long open() throws SQLException {
        Long id = TestDatabase.request(machine, employee, "APPROVED", "MEDIUM");
        TestDatabase.intervention(id, technician, manager, "IN_PROGRESS");
        return id;
    }

    private void solved(Map<Long, Boolean> symptoms, Long... causes) throws SQLException {
        Long id = open();
        diagnosis.saveObservations(id, symptoms, technician);
        for (Long cause : causes) {
            conclude(id, cause, HypothesisStatus.CONFIRMED, false);
        }
    }

    private void conclude(Long id, Long cause, HypothesisStatus status, boolean primary) throws SQLException {
        diagnosis.suspect(id, cause, null, technician);
        diagnosis.concludeCause(TestDatabase.value("SELECT id FROM cause_hypotheses WHERE maintenance_request_id = ? "
                + "AND cause_id = ?", id, cause), status, "Checked on site", primary, technician);
    }

    private DiagnosisService.View view() {
        return diagnosis.view(request, technician, RoleName.TECHNICIAN);
    }

    @Test
    void causesAreRankedOnlyOnceEnoughCasesExist() throws SQLException {
        for (int i = 0; i < 5; i++) {
            solved(Map.of(hissing, true, noise, false), leak);
            if (i < 4) {
                solved(Map.of(hissing, false, noise, true), bearing);
            }
        }
        diagnosis.saveObservations(request, Map.of(hissing, true), technician);
        assertEquals(9, view().getCaseCount());
        assertTrue(view().getSuggestions().isEmpty());
        assertFalse(view().getSimilarCases().isEmpty(), "Similar cases do not need a minimum");

        solved(Map.of(hissing, false, noise, true), bearing);
        List<DiagnosisService.Suggestion> suggestions = view().getSuggestions();
        assertEquals(leak, suggestions.get(0).getCause().getId());
        assertEquals("Likely", suggestions.get(0).getScore().getBand());
        assertEquals(1, suggestions.get(0).getReasonsFor().size());
        assertTrue(view().getNextCheck().contains("Check for"));

        conclude(request, leak, HypothesisStatus.RULED_OUT, false);
        settings.updateKnowledge(new KnowledgeSettings(5, 80, 0));
        assertEquals(List.of(bearing), view().getSuggestions().stream().map(s -> s.getCause().getId()).toList());
    }

    @Test
    void severalCausesCanBeConfirmedWithOnePrimary() throws SQLException {
        conclude(request, leak, HypothesisStatus.CONFIRMED, true);
        conclude(request, bearing, HypothesisStatus.CONFIRMED, true);
        assertEquals(2, view().getHypotheses().stream()
                .filter(h -> h.getStatus() == HypothesisStatus.CONFIRMED).count());
        assertEquals(List.of(bearing), view().getHypotheses().stream().filter(h -> h.isPrimaryCause())
                .map(h -> h.getCause().getId()).toList());
    }

    @Test
    void uncheckedIsNotAbsent() throws SQLException {
        diagnosis.saveObservations(request, Map.of(hissing, true, noise, false), technician);
        diagnosis.saveObservations(request, Map.of(hissing, false), technician);
        assertEquals("absent", state(hissing));
        assertEquals("unchecked", state(noise));
    }

    private String state(Long symptom) {
        return view().getSymptoms().stream().filter(s -> s.getSymptom().getId().equals(symptom)).findFirst()
                .orElseThrow().getState();
    }

    @Test
    void theRequesterCanStartTheDiagnosis() {
        Long created = new MaintenanceRequestService().create(employee, machine, "Strange sound", "It hisses loudly",
                Priority.LOW, List.of(hissing)).getId();
        assertTrue(diagnosis.view(created, manager, RoleName.MANAGER).getSymptoms().stream()
                .anyMatch(s -> s.getSymptom().getId().equals(hissing) && "present".equals(s.getState())));
    }

    @Test
    void onlyTheAssignedTechnicianRecordsAndEmployeesHaveNoAccess() throws SQLException {
        Long outsider = TestDatabase.user("TECHNICIAN");
        assertThrows(AccessDeniedException.class, () -> diagnosis.view(request, outsider, RoleName.TECHNICIAN));
        assertThrows(AccessDeniedException.class, () -> diagnosis.view(request, employee, RoleName.EMPLOYEE));
        assertThrows(AccessDeniedException.class,
                () -> diagnosis.saveObservations(request, Map.of(hissing, true), outsider));
        assertThrows(AccessDeniedException.class, () -> diagnosis.suspect(request, leak, null, manager));
        assertThrows(AccessDeniedException.class,
                () -> new SolutionService().search(null, null, null, RoleName.EMPLOYEE));
    }

    @Test
    void aNewFixBecomesADraftAndItsCauseIsListed() throws SQLException {
        diagnosis.recordAttempt(request, null, bearing, "Replace the bearing", "Remove, press in, grease",
                ImmediateResult.FULL, "Vibration back to normal", technician, RoleName.TECHNICIAN);
        assertEquals("Work in progress", view().getAttempts().get(0).getState());
        assertEquals("DRAFT", view().getAttempts().get(0).getAttempt().getSolution().getStatus().name());
        assertEquals(1, view().getHypotheses().size());
        Long draft = view().getAttempts().get(0).getAttempt().getSolution().getId();
        assertThrows(IllegalArgumentException.class, () -> diagnosis.recordAttempt(request, draft, null, null, null,
                ImmediateResult.NONE, "Again", technician, RoleName.TECHNICIAN));
    }
}
