package integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Intervention;
import entity.MaintenanceRequest;
import entity.MaintenanceRequestChecklistItem;
import enums.Priority;
import enums.RequestStatus;
import enums.RoleName;
import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.InterventionService;
import service.MaintenanceRequestService;
import service.PreventiveMaintenanceService;
import util.AccessDeniedException;

class Phase3PreventivePostgresIT {
    private String url;
    private String user;
    private String password;
    private Long managerId;
    private Long technicianId;
    private Long otherTechnicianId;
    private Long requesterId;
    private Long equipmentId;

    @BeforeEach
    void createFixture() throws SQLException {
        url = requiredEnvironment("MAINTENIX_TEST_DB_URL");
        user = requiredEnvironment("MAINTENIX_TEST_DB_USER");
        password = requiredEnvironment("MAINTENIX_TEST_DB_PASSWORD");
        String database = URI.create(url.substring("jdbc:".length())).getPath().substring(1);
        if (!database.matches("maintenix_phase1_it_[A-Za-z0-9_]+")
                || database.equalsIgnoreCase("maintenix")) {
            throw new IllegalStateException("Preventive maintenance integration tests require the isolated test database");
        }
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO roles(name) VALUES ('ADMIN'),('MANAGER'),('TECHNICIAN'),('EMPLOYEE') "
                    + "ON CONFLICT (name) DO NOTHING");
            managerId = insertUser(connection, "plan-manager", "ADMIN");
            technicianId = insertUser(connection, "plan-tech", "TECHNICIAN");
            otherTechnicianId = insertUser(connection, "plan-other-tech", "TECHNICIAN");
            requesterId = insertUser(connection, "plan-requester", "EMPLOYEE");
            equipmentId = insertEquipment(connection);
        }
    }

    @Test
    void catchUpCreatesOneRequestRecordsSkippedDatesAndMovesToFirstFutureDate() throws SQLException {
        LocalDate today = LocalDate.now();
        LocalDate firstDue = today.minusDays(3);
        Long planId = insertPlan(firstDue, 1);

        assertEquals(1, new PreventiveMaintenanceService().createDueRequests(today));
        assertEquals(0, new PreventiveMaintenanceService().createDueRequests(today));

        try (Connection connection = open();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT r.id, r.requester_id, r.preventive_due_date, r.preventive_duration_minutes, "
                             + "p.next_due_date, (SELECT COUNT(*) FROM maintenance_request_checklist_items c "
                             + "WHERE c.maintenance_request_id = r.id), h.details "
                             + "FROM maintenance_requests r JOIN preventive_maintenance_plans p "
                             + "ON p.id = r.preventive_plan_id JOIN maintenance_history h "
                             + "ON h.equipment_id = r.equipment_id AND h.action = 'Preventive request generated' "
                             + "WHERE r.preventive_plan_id = ?")) {
            query.setLong(1, planId);
            try (ResultSet result = query.executeQuery()) {
                assertTrue(result.next());
                assertEquals(managerId, result.getLong(2));
                assertEquals(firstDue, result.getDate(3).toLocalDate());
                assertEquals(90, result.getInt(4));
                assertEquals(today.plusDays(1), result.getDate(5).toLocalDate());
                assertEquals(2, result.getInt(6));
                String details = result.getString(7);
                assertTrue(details.contains("Created one request for due date " + firstDue));
                assertTrue(details.contains(firstDue.plusDays(1).toString()));
                assertTrue(details.contains(today.toString()));
                assertFalse(result.next(), "A missed plan should not generate more than one request");
            }
        }
        assertEquals(1, countRequestsForPlan(planId));
    }

    @Test
    void concurrentSchedulerRunsCreateOnlyOneDueRequest() throws Exception {
        LocalDate today = LocalDate.now();
        Long planId = insertPlan(today, 7);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Integer> first = workers.submit(() -> generateWhenReleased(today, ready, start));
            Future<Integer> second = workers.submit(() -> generateWhenReleased(today, ready, start));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            assertEquals(1, first.get(20, TimeUnit.SECONDS) + second.get(20, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            workers.shutdownNow();
            workers.awaitTermination(10, TimeUnit.SECONDS);
        }
        assertEquals(1, countRequestsForPlan(planId));
    }

    @Test
    void v6UniquePlanDueConstraintRejectsDuplicateAndMetadataMustBeComplete() throws SQLException {
        Long planId = insertPlan(LocalDate.now(), 30);
        new PreventiveMaintenanceService().createDueRequests(LocalDate.now());
        SQLException duplicate = assertThrows(SQLException.class, () -> {
            try (Connection connection = open();
                 PreparedStatement insert = connection.prepareStatement(
                         "INSERT INTO maintenance_requests(title, description, equipment_id, requester_id, "
                                 + "priority, status, preventive_plan_id, preventive_due_date, "
                                 + "preventive_duration_minutes) VALUES ('duplicate', 'test', ?, ?, 'MEDIUM', "
                                 + "'NEW', ?, ?, 90)")) {
                insert.setLong(1, equipmentId);
                insert.setLong(2, requesterId);
                insert.setLong(3, planId);
                insert.setObject(4, LocalDate.now());
                insert.executeUpdate();
            }
        });
        assertEquals("23505", duplicate.getSQLState());
        assertTrue(duplicate.getMessage().contains("uq_requests_preventive_plan_due"));

        SQLException incomplete = assertThrows(SQLException.class, () -> {
            try (Connection connection = open();
                 PreparedStatement insert = connection.prepareStatement(
                         "INSERT INTO maintenance_requests(title, description, equipment_id, requester_id, "
                                 + "priority, status, preventive_plan_id, preventive_due_date) "
                                 + "VALUES ('incomplete', 'test', ?, ?, 'MEDIUM', ?, ?, ?)")) {
                insert.setLong(1, equipmentId);
                insert.setLong(2, requesterId);
                insert.setString(3, "NEW");
                insert.setLong(4, planId);
                insert.setObject(5, LocalDate.now().plusDays(1));
                insert.executeUpdate();
            }
        });
        assertEquals("23514", incomplete.getSQLState());
        assertTrue(incomplete.getMessage().contains("ck_request_preventive_metadata"));
    }

    @Test
    void technicianMustOwnChecklistAndCompleteItBeforeInterventionCanFinish() throws SQLException {
        Long planId = insertPlan(LocalDate.now(), 30);
        assertEquals(1, new PreventiveMaintenanceService().createDueRequests(LocalDate.now()));
        Long requestId = requestId(planId);
        new MaintenanceRequestService().review(requestId, "approve", Priority.MEDIUM, null, managerId);
        LocalDateTime scheduled = LocalDateTime.now().plusDays(2).withSecond(0).withNano(0);
        InterventionService interventionService = new InterventionService();
        Intervention intervention = interventionService.assign(requestId, technicianId, scheduled, 90, managerId);
        interventionService.update(intervention.getId(), technicianId, "start", 0, null, "Inspection underway");

        assertThrows(IllegalArgumentException.class, () -> interventionService.update(
                intervention.getId(), technicianId, "complete", 0, null, "Inspection completed"));
        PreventiveMaintenanceService service = new PreventiveMaintenanceService();
        List<MaintenanceRequestChecklistItem> items =
                service.checklistForIntervention(intervention.getId(), technicianId, RoleName.TECHNICIAN);
        assertEquals(2, items.size());
        AccessDeniedException denied = assertThrows(AccessDeniedException.class, () -> service.setChecklistItem(
                intervention.getId(), items.get(0).getId(), true, otherTechnicianId));
        assertTrue(denied.getMessage().contains("not assigned"));

        for (MaintenanceRequestChecklistItem item : items) {
            service.setChecklistItem(intervention.getId(), item.getId(), true, technicianId);
        }
        Intervention completed = interventionService.update(intervention.getId(), technicianId,
                "complete", 0, null, "Inspection completed");
        assertEquals(RequestStatus.COMPLETED, completed.getStatus());
        assertNotNull(completed.getCompletionDate());
        try (Connection connection = open(); PreparedStatement query = connection.prepareStatement(
                "SELECT COUNT(*) FROM maintenance_request_checklist_items "
                        + "WHERE maintenance_request_id = ? AND completed = TRUE "
                        + "AND completed_by_id = ? AND completed_at IS NOT NULL")) {
            query.setLong(1, requestId);
            query.setLong(2, technicianId);
            try (ResultSet result = query.executeQuery()) {
                assertTrue(result.next());
                assertEquals(2, result.getInt(1));
            }
        }
    }

    private int generateWhenReleased(LocalDate today, CountDownLatch ready, CountDownLatch start) {
        ready.countDown();
        try {
            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Concurrent preventive run did not start");
            }
            return new PreventiveMaintenanceService().createDueRequests(today);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Concurrent preventive run was interrupted", e);
        }
    }

    private Long insertPlan(LocalDate due, int frequencyDays) throws SQLException {
        try (Connection connection = open();
             PreparedStatement plan = connection.prepareStatement(
                     "INSERT INTO preventive_maintenance_plans(name, equipment_id, created_by_id, frequency_days, "
                             + "estimated_duration_minutes, next_due_date, active) "
                             + "VALUES (?, ?, ?, ?, 90, ?, TRUE) RETURNING id")) {
            plan.setString(1, "Preventive integration plan " + UUID.randomUUID());
            plan.setLong(2, equipmentId);
            plan.setLong(3, managerId);
            plan.setInt(4, frequencyDays);
            plan.setObject(5, due);
            try (ResultSet result = plan.executeQuery()) {
                assertTrue(result.next());
                Long planId = result.getLong(1);
                try (PreparedStatement item = connection.prepareStatement(
                        "INSERT INTO preventive_plan_checklist_items(plan_id, position, item_text) "
                                + "VALUES (?, 1, 'Inspect equipment'), (?, 2, 'Record operating status')")) {
                    item.setLong(1, planId);
                    item.setLong(2, planId);
                    item.executeUpdate();
                }
                return planId;
            }
        }
    }

    private Long insertUser(Connection connection, String label, String role) throws SQLException {
        String suffix = UUID.randomUUID().toString().substring(0, 12);
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO users(username, email, password, first_name, last_name, role) "
                        + "VALUES (?, ?, 'integration-test-only', ?, 'Test', ?) RETURNING id")) {
            insert.setString(1, "phase3-" + label + "-" + suffix);
            insert.setString(2, "phase3-" + label + "-" + suffix + "@example.test");
            insert.setString(3, label);
            insert.setString(4, role);
            try (ResultSet result = insert.executeQuery()) {
                assertTrue(result.next());
                return result.getLong(1);
            }
        }
    }

    private Long insertEquipment(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO equipment(name, status, location) VALUES (?, 'OPERATIONAL', 'Phase 3 IT') RETURNING id")) {
            insert.setString(1, "Phase 3 IT equipment " + UUID.randomUUID());
            try (ResultSet result = insert.executeQuery()) {
                assertTrue(result.next());
                return result.getLong(1);
            }
        }
    }

    private long countRequestsForPlan(Long planId) throws SQLException {
        try (Connection connection = open();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT COUNT(*) FROM maintenance_requests WHERE preventive_plan_id = ?")) {
            query.setLong(1, planId);
            try (ResultSet result = query.executeQuery()) {
                assertTrue(result.next());
                return result.getLong(1);
            }
        }
    }

    private Long requestId(Long planId) throws SQLException {
        try (Connection connection = open();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT id FROM maintenance_requests WHERE preventive_plan_id = ?")) {
            query.setLong(1, planId);
            try (ResultSet result = query.executeQuery()) {
                assertTrue(result.next());
                return result.getLong(1);
            }
        }
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Set " + name + " to run PostgreSQL integration tests");
        }
        return value;
    }
}
