package integration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.MaintenanceRequest;
import enums.Priority;
import enums.RoleName;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.InterventionService;
import service.MaintenanceRequestService;
import service.PlanningService;
import service.UserService;
import util.AccessDeniedException;

/** Regression tests for defects found while auditing the original workflow. */
class WorkflowFixesPostgresIT {
    private Long manager;
    private Long technician;
    private Long otherTechnician;
    private Long employee;
    private Long equipment;

    @BeforeEach
    void fixture() throws SQLException {
        manager = TestDatabase.user("MANAGER");
        technician = TestDatabase.user("TECHNICIAN");
        otherTechnician = TestDatabase.user("TECHNICIAN");
        employee = TestDatabase.user("EMPLOYEE");
        equipment = TestDatabase.equipment("OPERATIONAL");
    }

    @Test
    void technicianCanFollowTheRequestTheySubmitted() {
        MaintenanceRequestService requests = new MaintenanceRequestService();
        MaintenanceRequest created = requests.create(technician, equipment, "Loose guard rail",
                "The guard rail moves when touched", Priority.LOW);

        assertDoesNotThrow(() -> requests.get(created.getId(), technician, RoleName.TECHNICIAN));
        assertTrue(requests.list(technician, RoleName.TECHNICIAN, null, null, null).stream()
                .anyMatch(r -> r.getId().equals(created.getId())));
        assertThrows(AccessDeniedException.class,
                () -> requests.get(created.getId(), otherTechnician, RoleName.TECHNICIAN));
    }

    @Test
    void rescheduleNotificationsOnlyLinkToPagesTheRecipientCanOpen() throws SQLException {
        Long request = TestDatabase.request(equipment, employee, "APPROVED", "MEDIUM");
        Long intervention = TestDatabase.intervention(request, technician, manager, "ASSIGNED");

        new InterventionService().plan(intervention, otherTechnician, LocalDateTime.now().plusDays(2), 60,
                "Technician on leave", manager);

        String latest = "SELECT target_path FROM notifications WHERE user_id = ? ORDER BY id DESC LIMIT 1";
        assertEquals("/requests/view?id=" + request, TestDatabase.value(latest, employee));
        assertNull(TestDatabase.value(latest, technician));
        assertEquals("/interventions/view?id=" + intervention, TestDatabase.value(latest, otherTechnician));
    }

    @Test
    void startingWorkKeepsAManualOutOfServiceStatus() throws SQLException {
        Long stopped = TestDatabase.equipment("OUT_OF_SERVICE");
        Long request = TestDatabase.request(stopped, employee, "APPROVED", "HIGH");
        Long intervention = TestDatabase.intervention(request, technician, manager, "ASSIGNED");
        InterventionService interventions = new InterventionService();

        interventions.update(intervention, technician, "start", 0, null, null);
        assertEquals("OUT_OF_SERVICE", TestDatabase.value("SELECT status FROM equipment WHERE id = ?", stopped));
        interventions.update(intervention, technician, "complete", 0, null, "Replaced the main fuse");
        assertEquals("OUT_OF_SERVICE", TestDatabase.value("SELECT status FROM equipment WHERE id = ?", stopped));
    }

    @Test
    void rejectingOrHoldingNeedsAReasonThatReachesTheRequester() throws SQLException {
        MaintenanceRequestService requests = new MaintenanceRequestService();
        Long request = TestDatabase.request(equipment, employee, "NEW", "LOW");

        assertThrows(IllegalArgumentException.class, () -> requests.review(request, "hold", null, " ", manager));
        requests.review(request, "hold", null, "Waiting for the yearly budget", manager);
        assertEquals("Waiting for the yearly budget",
                requests.get(request, employee, RoleName.EMPLOYEE).getReviewReason());
        String message = TestDatabase.value(
                "SELECT message FROM notifications WHERE user_id = ? ORDER BY id DESC LIMIT 1", employee);
        assertTrue(message.contains("Waiting for the yearly budget"));

        requests.review(request, "approve", null, null, manager);
        assertNull(requests.get(request, employee, RoleName.EMPLOYEE).getReviewReason());
    }

    @Test
    void usersChangeTheirOwnPasswordOnlyWithTheCurrentOne() throws SQLException {
        UserService users = new UserService();
        String initial = "Initial" + employee + "x";
        TestDatabase.update("UPDATE users SET password = ? WHERE id = ?",
                security.SecurityService.hashPassword(initial), employee);
        String username = TestDatabase.value("SELECT username FROM users WHERE id = ?", employee);

        assertThrows(IllegalArgumentException.class,
                () -> users.changePassword(employee, "wrong", "Changed123", "Changed123", "127.0.0.1"));
        assertThrows(IllegalArgumentException.class,
                () -> users.changePassword(employee, initial, "Changed123", "Different123", "127.0.0.1"));
        users.changePassword(employee, initial, "Changed123", "Changed123", "127.0.0.1");
        assertNull(users.authenticate(username, initial, "127.0.0.1"));
        assertEquals(employee, users.authenticate(username, "Changed123", "127.0.0.1").getId());
    }

    @Test
    void planningListsTheMostUrgentApprovedRequestsFirst() throws SQLException {
        for (String priority : List.of("LOW", "CRITICAL", "MEDIUM", "HIGH")) {
            TestDatabase.request(equipment, employee, "APPROVED", priority);
        }
        List<Priority> order = new PlanningService().approvedRequests().stream()
                .filter(r -> r.getEquipment().getId().equals(equipment)).map(MaintenanceRequest::getPriority).toList();
        assertEquals(List.of(Priority.CRITICAL, Priority.HIGH, Priority.MEDIUM, Priority.LOW), order);
    }
}
