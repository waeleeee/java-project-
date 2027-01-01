package integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.MaintenanceRequest;
import enums.ImmediateResult;
import enums.RecurrenceAssessment;
import enums.ReviewStance;
import enums.RoleName;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import service.CatalogueService;
import service.DiagnosisService;
import service.InterventionService;
import service.MaintenanceRequestService;
import service.OutcomeService;
import service.SolutionService;
import util.AccessDeniedException;
import util.ConflictException;

/** Life of a repair result: when it becomes evidence, when it does not, and that nothing can bypass the rules. */
class KnowledgeOutcomePostgresIT {
    private static final int DAYS = 14;
    private final OutcomeService outcomes = new OutcomeService();
    private final SolutionService solutions = new SolutionService();
    private final DiagnosisService diagnosis = new DiagnosisService();
    private Long manager;
    private Long technician;
    private Long otherTechnician;
    private Long employee;
    private Long type;
    private Long machine;
    private Long cause;
    private Long solution;

    @BeforeEach
    void fixture() throws SQLException {
        manager = TestDatabase.user("MANAGER");
        technician = TestDatabase.user("TECHNICIAN");
        otherTechnician = TestDatabase.user("TECHNICIAN");
        employee = TestDatabase.user("EMPLOYEE");
        type = TestDatabase.equipmentType(DAYS);
        machine = TestDatabase.equipment("OPERATIONAL", type);
        cause = TestDatabase.named("causes", null);
        solution = solutions.create(type, cause, "Replace the gasket", "Isolate, replace, test", technician,
                RoleName.TECHNICIAN).getId();
        solutions.publish(solution, manager, RoleName.MANAGER);
    }

    /** Runs the real workflow and returns the attempt. */
    private Long repair(Long requester, ImmediateResult result) throws SQLException {
        Long request = TestDatabase.request(machine, requester, "APPROVED", "MEDIUM");
        Long intervention = TestDatabase.intervention(request, technician, manager, "IN_PROGRESS");
        diagnosis.recordAttempt(request, solution, null, null, null, result, "Pressure test", technician,
                RoleName.TECHNICIAN);
        new InterventionService().update(intervention, technician, "complete", 0, null, "Repair done");
        return TestDatabase.value("SELECT id FROM repair_attempts WHERE intervention_id = ?", intervention);
    }

    private static Long requestOf(Long attempt) throws SQLException {
        return TestDatabase.value("SELECT i.maintenance_request_id FROM repair_attempts a "
                + "JOIN interventions i ON i.id = a.intervention_id WHERE a.id = ?", attempt);
    }

    private static String outcome(Long attempt) throws SQLException {
        return TestDatabase.value("SELECT outcome FROM outcome_decisions WHERE repair_attempt_id = ? "
                + "AND superseded_at IS NULL", attempt);
    }

    private Long reportReturn(Long attempt, LocalDate date) throws SQLException {
        MaintenanceRequest created = outcomes.reportReturn(requestOf(attempt), date, "The same leak is back", employee,
                RoleName.EMPLOYEE);
        return TestDatabase.value("SELECT id FROM recurrences WHERE new_request_id = ?", created.getId());
    }

    private static void rejected(String rule, Executable write) {
        SQLException error = assertThrows(SQLException.class, write);
        assertEquals("23514", error.getSQLState(), error.getMessage());
        assertTrue(error.getMessage().contains(rule), error.getMessage());
    }

    private SolutionService.Rated rated() {
        return solutions.detail(solution, manager, RoleName.MANAGER).getRated();
    }

    @Test
    void completingAnInterventionIsNotASuccess() throws SQLException {
        Long attempt = repair(employee, ImmediateResult.FULL);
        assertNull(outcome(attempt));
        assertEquals(0, rated().getRepairs());
        assertThrows(IllegalArgumentException.class, () -> outcomes.confirmFixed(requestOf(attempt), null, employee));
        TestDatabase.age(attempt, DAYS);
        assertNull(outcome(attempt), "Time passing without an answer proves nothing");
        outcomes.confirmFixed(requestOf(attempt), "Works well", employee);
        assertEquals("FULL_SUCCESS", outcome(attempt));
        assertEquals(1, rated().getFull());
        assertThrows(IllegalArgumentException.class, () -> outcomes.confirmFixed(requestOf(attempt), null, employee));
    }

    @Test
    void failuresAndPartialImprovementsCountImmediatelyInTheirOwnCategory() throws SQLException {
        assertEquals("FAILED", outcome(repair(employee, ImmediateResult.NONE)));
        assertEquals("PARTIAL_SUCCESS", outcome(repair(employee, ImmediateResult.PARTIAL)));
        assertEquals(1, rated().getPartial());
        assertEquals(1, rated().getFailed());
        assertEquals(0, rated().getFull());
    }

    @Test
    void onlyIndependentPeopleCanSupportASuccess() throws SQLException {
        Long own = repair(technician, ImmediateResult.FULL);
        TestDatabase.age(own, DAYS);
        assertFalse(outcomes.followUp(new MaintenanceRequestService().get(requestOf(own), technician,
                RoleName.TECHNICIAN), technician, RoleName.TECHNICIAN).isCanConfirm());
        assertThrows(IllegalArgumentException.class, () -> outcomes.confirmFixed(requestOf(own), null, technician));
        assertThrows(AccessDeniedException.class,
                () -> outcomes.recordCheck(own, "7 bar held", otherTechnician, RoleName.TECHNICIAN));
        assertThrows(IllegalArgumentException.class, () -> outcomes.recordCheck(own, " ", manager, RoleName.MANAGER));
        outcomes.recordCheck(own, "7 bar held for 30 minutes", manager, RoleName.MANAGER);
        assertEquals("FULL_SUCCESS", outcome(own));
    }

    @Test
    void aReturnWithinThePeriodIsDisputedUntilSomeoneElseRules() throws SQLException {
        Long attempt = repair(employee, ImmediateResult.FULL);
        Long recurrence = reportReturn(attempt, LocalDate.now());
        assertNull(outcome(attempt));
        assertThrows(ConflictException.class, () -> reportReturn(attempt, LocalDate.now()));
        TestDatabase.age(attempt, 1);
        new CatalogueService().addExpert(technician, type);
        assertThrows(AccessDeniedException.class, () -> outcomes.rule(recurrence, RecurrenceAssessment.SAME_FAULT,
                "Not my fault", technician, RoleName.TECHNICIAN));
        assertThrows(AccessDeniedException.class, () -> outcomes.rule(recurrence, RecurrenceAssessment.SAME_FAULT,
                "No rights", otherTechnician, RoleName.TECHNICIAN));
        assertThrows(IllegalArgumentException.class,
                () -> outcomes.rule(recurrence, RecurrenceAssessment.SAME_FAULT, "", manager, RoleName.MANAGER));
        new CatalogueService().addExpert(otherTechnician, type);
        outcomes.rule(recurrence, RecurrenceAssessment.SAME_FAULT, "Gasket leaks again", otherTechnician,
                RoleName.TECHNICIAN);
        assertEquals("PROBLEM_RETURNED", outcome(attempt));
        assertEquals(1, rated().getReturned());
        assertThrows(ConflictException.class, () -> outcomes.rule(recurrence, RecurrenceAssessment.DIFFERENT_FAULT,
                "Second opinion", manager, RoleName.MANAGER));
    }

    @Test
    void aReturnDiscoveredLateReplacesTheSuccessButKeepsItsHistory() throws SQLException {
        Long attempt = repair(employee, ImmediateResult.FULL);
        TestDatabase.age(attempt, DAYS + 2);
        outcomes.confirmFixed(requestOf(attempt), null, employee);
        Long recurrence = reportReturn(attempt, LocalDate.now().minusDays(5));
        assertEquals("FULL_SUCCESS", outcome(attempt));
        outcomes.rule(recurrence, RecurrenceAssessment.SAME_FAULT, "Log shows an earlier leak", manager, RoleName.MANAGER);
        assertEquals("PROBLEM_RETURNED", outcome(attempt));
        assertEquals(2L, (Long) TestDatabase.value("SELECT COUNT(*) FROM outcome_decisions WHERE repair_attempt_id = ?",
                attempt));
    }

    @Test
    void aReturnAfterThePeriodKeepsTheSuccess() throws SQLException {
        Long attempt = repair(employee, ImmediateResult.FULL);
        TestDatabase.age(attempt, DAYS + 30);
        outcomes.confirmFixed(requestOf(attempt), null, employee);
        Long recurrence = reportReturn(attempt, LocalDate.now());
        outcomes.rule(recurrence, RecurrenceAssessment.SAME_FAULT, "Worn again", manager, RoleName.MANAGER);
        assertEquals("FULL_SUCCESS", outcome(attempt));
        assertEquals("SAME_FAULT", TestDatabase.value("SELECT assessment FROM recurrences WHERE id = ?", recurrence));
    }

    @Test
    void differentFaultKeepsWaitingAndUnclearCountsNothing() throws SQLException {
        Long waiting = repair(employee, ImmediateResult.FULL);
        outcomes.rule(reportReturn(waiting, LocalDate.now()), RecurrenceAssessment.DIFFERENT_FAULT,
                "A loose cable, not the gasket", manager, RoleName.MANAGER);
        assertNull(outcome(waiting));
        Long unclear = repair(employee, ImmediateResult.FULL);
        outcomes.rule(reportReturn(unclear, LocalDate.now()), RecurrenceAssessment.UNCLEAR,
                "Machine already dismantled", manager, RoleName.MANAGER);
        assertEquals("INCONCLUSIVE", outcome(unclear));
        assertEquals(0, rated().getRepairs());
        assertEquals(1, rated().getInconclusive());
    }

    @Test
    void twoManagersCannotBothDecideTheSameReturn() throws Exception {
        Long attempt = repair(employee, ImmediateResult.FULL);
        Long recurrence = reportReturn(attempt, LocalDate.now());
        Long second = TestDatabase.user("MANAGER");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Callable<Boolean>> rulings = List.of(manager, second).stream().map(judge -> (Callable<Boolean>) () -> {
                try {
                    outcomes.rule(recurrence, RecurrenceAssessment.SAME_FAULT, "Seen on site", judge, RoleName.MANAGER);
                    return true;
                } catch (ConflictException e) {
                    return false;
                }
            }).toList();
            int accepted = 0;
            for (Future<Boolean> result : pool.invokeAll(rulings)) {
                accepted += result.get() ? 1 : 0;
            }
            assertEquals(1, accepted);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1L, (Long) TestDatabase.value("SELECT COUNT(*) FROM outcome_decisions WHERE repair_attempt_id = ?",
                attempt));
    }

    @Test
    void directSqlCannotInventASuccess() throws SQLException {
        Long attempt = repair(employee, ImmediateResult.FULL);
        Long other = repair(employee, ImmediateResult.FULL);
        String decision = "INSERT INTO outcome_decisions(repair_attempt_id, outcome, basis, decided_by_id, reason, "
                + "supporting_feedback_id) VALUES (?, ?, ?, ?, 'x', ?)";
        String feedback = "INSERT INTO outcome_feedback(repair_attempt_id, type, given_by_id, observed_on) "
                + "VALUES (?, 'EMPLOYEE_CONFIRMATION', ?, CURRENT_DATE) RETURNING id";
        Long early = TestDatabase.value(feedback, other, employee);
        rejected("after the observation period", () -> TestDatabase.update(decision, other, "FULL_SUCCESS",
                "EMPLOYEE_CONFIRMATION", employee, early));
        TestDatabase.age(attempt, DAYS);
        rejected("independent feedback", () -> TestDatabase.update(decision, attempt, "FULL_SUCCESS",
                "EMPLOYEE_CONFIRMATION", employee, null));
        rejected("technician check only", () -> TestDatabase.update(decision, attempt, "FULL_SUCCESS",
                "TECHNICIAN_CHECK", technician, null));
        rejected("a ruling needs a reported return", () -> TestDatabase.update(decision, attempt, "FULL_SUCCESS",
                "RULING", manager, null));
        Long self = TestDatabase.value(feedback, attempt, technician);
        rejected("independent feedback", () -> TestDatabase.update(decision, attempt, "FULL_SUCCESS",
                "EMPLOYEE_CONFIRMATION", technician, self));
        SQLException foreign = assertThrows(SQLException.class, () -> TestDatabase.update(decision, attempt,
                "FULL_SUCCESS", "EMPLOYEE_CONFIRMATION", employee, early));
        assertEquals("23503", foreign.getSQLState(), "Feedback about another repair must be refused");
        assertNull(outcome(attempt));
    }

    @Test
    void directSqlCannotRewriteHistory() throws SQLException {
        Long attempt = repair(employee, ImmediateResult.FULL);
        TestDatabase.age(attempt, DAYS);
        outcomes.confirmFixed(requestOf(attempt), null, employee);
        for (String write : List.of("UPDATE outcome_decisions SET outcome = 'FAILED' WHERE repair_attempt_id = ?",
                "DELETE FROM outcome_decisions WHERE repair_attempt_id = ?",
                "UPDATE outcome_feedback SET details = 'edited' WHERE repair_attempt_id = ?",
                "DELETE FROM outcome_feedback WHERE repair_attempt_id = ?")) {
            rejected("cannot be changed or deleted", () -> TestDatabase.update(write, attempt));
        }
        rejected("completed repair attempt", () -> TestDatabase.update(
                "UPDATE repair_attempts SET immediate_result = 'NONE' WHERE id = ?", attempt));
        rejected("new version", () -> TestDatabase.update("UPDATE solutions SET steps = 'other' WHERE id = ?", solution));
    }

    @Test
    void aTechnicianCanRemoveAMistakeBeforeCompletion() throws SQLException {
        Long request = TestDatabase.request(machine, employee, "APPROVED", "LOW");
        TestDatabase.intervention(request, technician, manager, "IN_PROGRESS");
        diagnosis.recordAttempt(request, solution, null, null, null, ImmediateResult.NONE, "Mistake", technician,
                RoleName.TECHNICIAN);
        Long attempt = TestDatabase.value("SELECT MAX(id) FROM repair_attempts");
        assertThrows(AccessDeniedException.class, () -> diagnosis.removeAttempt(attempt, otherTechnician));
        diagnosis.removeAttempt(attempt, technician);
        assertNull(TestDatabase.value("SELECT id FROM repair_attempts WHERE id = ?", attempt));
    }

    @Test
    void requestersAreAskedOnceThenRemindedOnce() throws SQLException {
        Long attempt = repair(employee, ImmediateResult.FULL);
        String count = "SELECT COUNT(*) FROM notifications WHERE user_id = ? AND title LIKE '%did the repair last%' "
                + "OR user_id = ? AND title = 'Did the repair last?'";
        LocalDateTime now = LocalDateTime.now();
        outcomes.sendFollowUps(now);
        assertEquals(0L, (Long) TestDatabase.value(count, employee, employee));
        TestDatabase.age(attempt, DAYS);
        outcomes.sendFollowUps(now);
        outcomes.sendFollowUps(now.plusDays(6));
        assertEquals(1L, (Long) TestDatabase.value(count, employee, employee));
        outcomes.sendFollowUps(now.plusDays(8));
        outcomes.sendFollowUps(now.plusDays(30));
        assertEquals(2L, (Long) TestDatabase.value(count, employee, employee));
        assertNull(outcome(attempt));
    }

    @Test
    void opinionsMoveTheStartingValueButNeverTheCounts() throws SQLException {
        new CatalogueService().addExpert(technician, type);
        assertThrows(AccessDeniedException.class, () -> solutions.review(solution, ReviewStance.SUPPORTS, "Mine",
                technician, RoleName.TECHNICIAN));
        assertThrows(AccessDeniedException.class, () -> solutions.review(solution, ReviewStance.SUPPORTS, "Not an expert",
                manager, RoleName.MANAGER));
        new CatalogueService().addExpert(otherTechnician, type);
        solutions.review(solution, ReviewStance.SUPPORTS, "Standard fix", otherTechnician, RoleName.TECHNICIAN);
        assertEquals(80, rated().getReliability().getFullPercent());
        assertEquals(0, rated().getRepairs());
        solutions.review(solution, ReviewStance.OPPOSES, "New bulletin advises against it", otherTechnician,
                RoleName.TECHNICIAN);
        assertEquals(20, rated().getReliability().getFullPercent());
        assertEquals(1, rated().getReviews());
    }

    @Test
    void usedSolutionsAreVersioned() throws SQLException {
        repair(employee, ImmediateResult.PARTIAL);
        Long next = solutions.edit(solution, "Replace the gasket", "Isolate, clean, replace, test", technician,
                RoleName.TECHNICIAN).getId();
        assertNotEquals(solution, next);
        assertThrows(AccessDeniedException.class, () -> solutions.publish(next, technician, RoleName.TECHNICIAN));
        solutions.publish(next, manager, RoleName.MANAGER);
        assertEquals("RETIRED", TestDatabase.value("SELECT status FROM solutions WHERE id = ?", solution));
        assertEquals(1, rated().getPartial());
        assertEquals(0, solutions.detail(next, manager, RoleName.MANAGER).getRated().getRepairs());
    }
}
