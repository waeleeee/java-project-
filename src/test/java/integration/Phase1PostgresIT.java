package integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Intervention;
import entity.MaintenanceHistory;
import entity.MaintenanceRequest;
import enums.Priority;
import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import enums.RequestStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.InterventionService;
import service.ApplicationSettingsService;
import service.MaintenanceRequestService;
import service.PlanningService;
import service.SlaAlertService;
import util.ConflictException;
import util.Db;

class Phase1PostgresIT {
    private static final String ACTIVE_INTERVENTION_CONSTRAINT =
            "uq_interventions_one_active_per_request";
    private static final long LEGACY_TECHNICIAN_ID = 9003L;

    private String testUrl;
    private String testUser;
    private String testPassword;
    private Fixture fixture;

    @BeforeAll
    static void requireDedicatedTestDatabase() throws SQLException {
        String url = requiredEnvironment("MAINTENIX_TEST_DB_URL");
        String databaseName = URI.create(url.substring("jdbc:".length())).getPath().substring(1);
        if (!databaseName.matches("maintenix_phase1_it_[A-Za-z0-9_]+")
                || databaseName.equalsIgnoreCase("maintenix")) {
            throw new IllegalStateException("PostgreSQL integration tests require a dedicated "
                    + "maintenix_phase1_it_* database; refusing to use " + databaseName);
        }
        try (Connection connection = open(url); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT current_database()")) {
            assertTrue(result.next());
            assertEquals(databaseName, result.getString(1));
        }
    }

    @BeforeEach
    void createFixture() throws SQLException {
        testUrl = requiredEnvironment("MAINTENIX_TEST_DB_URL");
        testUser = requiredEnvironment("MAINTENIX_TEST_DB_USER");
        testPassword = requiredEnvironment("MAINTENIX_TEST_DB_PASSWORD");
        try (Connection connection = openTestDatabase(); Statement statement = connection.createStatement()) {
            for (String role : new String[] {"ADMIN", "TECHNICIAN", "EMPLOYEE"}) {
                statement.executeUpdate("INSERT INTO roles(name) VALUES ('" + role + "') ON CONFLICT (name) DO NOTHING");
            }
            Long requesterId = insertUser(connection, "requester", "EMPLOYEE");
            Long managerId = insertUser(connection, "manager", "ADMIN");
            Long firstTechnicianId = insertUser(connection, "tech-one", "TECHNICIAN");
            Long secondTechnicianId = insertUser(connection, "tech-two", "TECHNICIAN");
            Long equipmentId = insertEquipment(connection);
            Long requestId = insertApprovedRequest(connection, equipmentId, requesterId);
            fixture = new Fixture(requesterId, managerId, firstTechnicianId, secondTechnicianId, equipmentId, requestId);
        }
    }

    @Test
    void concurrentAssignmentsProduceOneSuccessAndOneClearConflict() throws Exception {
        installAssignmentDelayTrigger();
        ExecutorService workers = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Throwable> first = workers.submit(
                    () -> attemptAssignment(fixture.firstTechnicianId(), ready, start));
            Future<Throwable> second = workers.submit(
                    () -> attemptAssignment(fixture.secondTechnicianId(), ready, start));
            assertTrue(ready.await(10, TimeUnit.SECONDS), "Both assignment workers should be ready");
            start.countDown();

            Throwable firstResult = first.get(20, TimeUnit.SECONDS);
            Throwable secondResult = second.get(20, TimeUnit.SECONDS);
            assertTrue((firstResult == null) ^ (secondResult == null),
                    "Exactly one concurrent assignment should commit");
            Throwable conflict = firstResult == null ? secondResult : firstResult;
            assertInstanceOf(ConflictException.class, conflict);
            assertTrue(conflict.getMessage().contains("active intervention")
                            || conflict.getMessage().contains("changed while you were working"),
                    "The losing assignment should receive a user-facing conflict");

            try (Connection connection = openTestDatabase();
                 PreparedStatement query = connection.prepareStatement(
                         "SELECT COUNT(*) FROM interventions WHERE maintenance_request_id = ? "
                                 + "AND status IN ('ASSIGNED', 'IN_PROGRESS')")) {
                query.setLong(1, fixture.requestId());
                try (ResultSet result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals(1, result.getInt(1));
                }
            }
        } finally {
            start.countDown();
            workers.shutdownNow();
            workers.awaitTermination(10, TimeUnit.SECONDS);
            removeAssignmentDelayTrigger();
        }
    }

    @Test
    void v4PartialUniqueIndexRejectsASecondActiveIntervention() throws SQLException {
        insertIntervention("ASSIGNED", fixture.firstTechnicianId());
        insertIntervention("COMPLETED", fixture.secondTechnicianId());
        SQLException conflict = org.junit.jupiter.api.Assertions.assertThrows(SQLException.class,
                () -> insertIntervention("IN_PROGRESS", fixture.secondTechnicianId()));
        assertEquals("23505", conflict.getSQLState());
        assertNotNull(conflict.getMessage());
        assertTrue(conflict.getMessage().contains(ACTIVE_INTERVENTION_CONSTRAINT),
                "PostgreSQL should identify the V4 constraint");
    }

    @Test
    void v5BackfillsLegacyDurationsAndSlaWithoutRejectingOverlappingBookings() throws SQLException {
        try (Connection connection = openTestDatabase(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM interventions "
                     + "WHERE id IN (9001, 9002) AND estimated_duration_minutes = 120 "
                     + "AND planned_end_date = scheduled_date + INTERVAL '2 hours' "
                     + "AND technician_id = " + LEGACY_TECHNICIAN_ID)) {
            assertTrue(result.next());
            assertEquals(2, result.getInt(1));
        }
        try (Connection connection = openTestDatabase(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM interventions "
                     + "WHERE id IN (9001, 9002) AND scheduled_date < planned_end_date")) {
            assertTrue(result.next());
            assertEquals(2, result.getInt(1), "V5 must not reject the pre-existing overlapping appointments");
        }
        try (Connection connection = openTestDatabase(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM maintenance_requests "
                     + "WHERE (id = 9001 AND sla_due_at = created_at + INTERVAL '4 hours') "
                     + "OR (id = 9002 AND sla_due_at = created_at + INTERVAL '24 hours')")) {
            assertTrue(result.next());
            assertEquals(2, result.getInt(1), "Legacy SLA dates must use creation time and priority defaults");
        }
    }

    @Test
    void schedulingRejectsOverlappingBookingsForTheSameTechnician() {
        LocalDateTime slot = LocalDateTime.now().plusDays(2).withSecond(0).withNano(0);
        InterventionService service = new InterventionService();
        service.assign(fixture.requestId(), fixture.firstTechnicianId(), slot, 120, fixture.managerId());
        Long secondRequest = insertApprovedRequest(fixture.equipmentId(), fixture.requesterId());

        ConflictException conflict = org.junit.jupiter.api.Assertions.assertThrows(ConflictException.class,
                () -> service.assign(secondRequest, fixture.firstTechnicianId(), slot.plusMinutes(30),
                        60, fixture.managerId()));
        assertTrue(conflict.getMessage().contains("overlapping booking"));
    }

    @Test
    void technicianUnavailabilityBlocksNewAssignments() {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withSecond(0).withNano(0);
        new PlanningService().addUnavailability(fixture.firstTechnicianId(), start, start.plusHours(4),
                "Approved leave", fixture.managerId());

        ConflictException conflict = org.junit.jupiter.api.Assertions.assertThrows(ConflictException.class,
                () -> new InterventionService().assign(fixture.requestId(), fixture.firstTechnicianId(),
                        start.plusHours(1), 60, fixture.managerId()));
        assertTrue(conflict.getMessage().contains("unavailable"));
    }

    @Test
    void suggestionsPreferAnAvailableTechnicianWithTheEquipmentSpecialty() {
        String specialty = "Phase2-" + UUID.randomUUID();
        try (Connection connection = openTestDatabase();
             PreparedStatement equipment = connection.prepareStatement(
                     "UPDATE equipment SET required_specialty = ? WHERE id = ?");
             PreparedStatement technician = connection.prepareStatement(
                     "UPDATE users SET specialty = ? WHERE id = ?")) {
            equipment.setString(1, specialty);
            equipment.setLong(2, fixture.equipmentId());
            equipment.executeUpdate();
            technician.setString(1, specialty);
            technician.setLong(2, fixture.firstTechnicianId());
            technician.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to prepare the unique specialty suggestion fixture", e);
        }
        LocalDateTime slot = LocalDateTime.now().plusDays(20).withSecond(0).withNano(0);
        List<PlanningService.TechnicianSuggestion> suggestions =
                new PlanningService().suggestions(fixture.requestId(), slot, 120);

        assertEquals(fixture.firstTechnicianId(), suggestions.get(0).getTechnician().getId());
        assertTrue(suggestions.get(0).isAvailable());
        assertTrue(suggestions.get(0).isSpecialtyMatch());
    }

    @Test
    void overdueSlaNotificationsAreSentOnce() {
        MaintenanceRequest created = new MaintenanceRequestService().create(fixture.requesterId(),
                fixture.equipmentId(), "Overdue notification test", "Verify overdue SLA notification handling.",
                Priority.MEDIUM);
        assertNotNull(created.getSlaDueAt());
        assertEquals(created.getCreatedAt().plusHours(new ApplicationSettingsService().slaHours(Priority.MEDIUM)),
                created.getSlaDueAt());
        Db.tx(() -> {
            MaintenanceRequest request = new repository.MaintenanceRequestRepository().findById(created.getId());
            request.setSlaDueAt(LocalDateTime.now().minusHours(1));
        });

        assertTrue(new SlaAlertService().notifyOverdueRequests() > 0);
        assertEquals(0, new SlaAlertService().notifyOverdueRequests());
    }

    @Test
    void priorityChangesAndEditableSlaTargetsRecalculateFromRequestCreationTime() {
        MaintenanceRequest created = new MaintenanceRequestService().create(fixture.requesterId(),
                fixture.equipmentId(), "SLA priority test", "Verify the request SLA date changes.",
                Priority.LOW);
        LocalDateTime createdAt = created.getCreatedAt();
        MaintenanceRequest reviewed = new MaintenanceRequestService().review(created.getId(), "approve",
                Priority.CRITICAL, null, fixture.managerId());
        assertEquals(createdAt.plusHours(4), reviewed.getSlaDueAt());

        ApplicationSettingsService settings = new ApplicationSettingsService();
        var current = settings.current();
        Priority defaultPriority = Priority.valueOf(current.get("defaultPriority"));
        int critical = Integer.parseInt(current.get("slaCriticalHours"));
        int high = Integer.parseInt(current.get("slaHighHours"));
        int medium = Integer.parseInt(current.get("slaMediumHours"));
        int low = Integer.parseInt(current.get("slaLowHours"));
        try {
            settings.update(current.get("organizationName"), current.get("supportEmail"), defaultPriority,
                    5, 30, 80, 170);
            reviewed = new MaintenanceRequestService().get(reviewed.getId(), fixture.managerId(),
                    enums.RoleName.ADMIN);
            assertEquals(createdAt.plusHours(5), reviewed.getSlaDueAt());
        } finally {
            settings.update(current.get("organizationName"), current.get("supportEmail"), defaultPriority,
                    critical, high, medium, low);
        }
    }

    @Test
    void reassignmentOfInProgressWorkPreservesWorkHistoryAndNotifiesBothTechnicians() throws SQLException {
        LocalDateTime firstStart = LocalDateTime.now().plusDays(4).withSecond(0).withNano(0);
        InterventionService service = new InterventionService();
        Intervention assigned = service.assign(fixture.requestId(), fixture.firstTechnicianId(), firstStart,
                120, fixture.managerId());
        service.update(assigned.getId(), fixture.firstTechnicianId(), "start", 0,
                "Checked the control panel", "Replaced a damaged relay");
        LocalDateTime newStart = LocalDateTime.now().plusDays(5).withSecond(0).withNano(0);

        Intervention moved = service.plan(assigned.getId(), fixture.secondTechnicianId(), newStart,
                180, "Shift coverage", fixture.managerId());
        assertEquals(RequestStatus.IN_PROGRESS, moved.getStatus());
        assertEquals(fixture.secondTechnicianId(), moved.getTechnician().getId());
        assertEquals("Replaced a damaged relay", moved.getWorkPerformed());

        List<MaintenanceHistory> history = Db.read(() -> new repository.MaintenanceHistoryRepository()
                .findByIntervention(assigned.getId()));
        assertTrue(history.get(0).getDetails().contains("Shift coverage"));
        assertTrue(history.get(0).getDetails().contains("Replaced a damaged relay"));
        try (Connection connection = openTestDatabase();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT COUNT(*) FROM notifications WHERE user_id IN (?, ?) "
                             + "AND title IN ('Intervention reassigned', 'Intervention assigned to you')")) {
            query.setLong(1, fixture.firstTechnicianId());
            query.setLong(2, fixture.secondTechnicianId());
            try (ResultSet result = query.executeQuery()) {
                assertTrue(result.next());
                assertEquals(2, result.getInt(1));
            }
        }
    }

    private Throwable attemptAssignment(Long technicianId, CountDownLatch ready, CountDownLatch start) {
        ready.countDown();
        try {
            if (!start.await(10, TimeUnit.SECONDS)) {
                return new IllegalStateException("Assignment start barrier timed out");
            }
            new InterventionService().assign(fixture.requestId(), technicianId,
                    LocalDateTime.now().plusDays(1), fixture.managerId());
            return null;
        } catch (Throwable failure) {
            return failure;
        }
    }

    private void installAssignmentDelayTrigger() throws SQLException {
        try (Connection connection = openTestDatabase(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE OR REPLACE FUNCTION phase1_test_assignment_delay() RETURNS trigger
                    LANGUAGE plpgsql AS $$
                    BEGIN
                        IF NEW.maintenance_request_id = %d THEN
                            PERFORM pg_sleep(3);
                        END IF;
                        RETURN NEW;
                    END;
                    $$
                    """.formatted(fixture.requestId()));
            statement.execute("""
                    CREATE TRIGGER phase1_test_assignment_delay_trigger
                    BEFORE INSERT ON interventions
                    FOR EACH ROW EXECUTE FUNCTION phase1_test_assignment_delay()
                    """);
        }
    }

    private void removeAssignmentDelayTrigger() throws SQLException {
        try (Connection connection = openTestDatabase(); Statement statement = connection.createStatement()) {
            statement.execute("DROP TRIGGER IF EXISTS phase1_test_assignment_delay_trigger ON interventions");
            statement.execute("DROP FUNCTION IF EXISTS phase1_test_assignment_delay()");
        }
    }

    private void insertIntervention(String status, Long technicianId) throws SQLException {
        try (Connection connection = openTestDatabase();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO interventions (maintenance_request_id, technician_id, assigned_by_id, "
                             + "priority, status) VALUES (?, ?, ?, 'MEDIUM', ?)")) {
            insert.setLong(1, fixture.requestId());
            insert.setLong(2, technicianId);
            insert.setLong(3, fixture.managerId());
            insert.setString(4, status);
            insert.executeUpdate();
        }
    }

    private Long insertUser(Connection connection, String label, String role) throws SQLException {
        String suffix = UUID.randomUUID().toString().substring(0, 12);
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO users(username, email, password, first_name, last_name, role, specialty) "
                        + "VALUES (?, ?, 'integration-test-only', ?, 'Test', ?, ?) RETURNING id")) {
            insert.setString(1, "phase1-" + label + "-" + suffix);
            insert.setString(2, "phase1-" + label + "-" + suffix + "@example.test");
            insert.setString(3, label);
            insert.setString(4, role);
            insert.setString(5, "tech-one".equals(label) ? "Electrical"
                    : "tech-two".equals(label) ? "Mechanical" : null);
            try (ResultSet result = insert.executeQuery()) {
                assertTrue(result.next());
                return result.getLong(1);
            }
        }
    }

    private Long insertEquipment(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO equipment(name, status, location, required_specialty) "
                        + "VALUES (?, 'OPERATIONAL', 'Integration test', 'Electrical') "
                        + "RETURNING id")) {
            insert.setString(1, "Phase 1 IT equipment " + UUID.randomUUID());
            try (ResultSet result = insert.executeQuery()) {
                assertTrue(result.next());
                return result.getLong(1);
            }
        }
    }

    private Long insertApprovedRequest(Connection connection, Long equipmentId, Long requesterId) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO maintenance_requests(title, description, equipment_id, requester_id, priority, status) "
                        + "VALUES (?, 'Integration test request description', ?, ?, 'MEDIUM', 'APPROVED') RETURNING id")) {
            insert.setString(1, "Phase 1 IT request " + UUID.randomUUID());
            insert.setLong(2, equipmentId);
            insert.setLong(3, requesterId);
            try (ResultSet result = insert.executeQuery()) {
                assertTrue(result.next());
                return result.getLong(1);
            }
        }
    }

    private Long insertApprovedRequest(Long equipmentId, Long requesterId) {
        try (Connection connection = openTestDatabase()) {
            return insertApprovedRequest(connection, equipmentId, requesterId);
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to create a second approved test request", e);
        }
    }

    private Connection openTestDatabase() throws SQLException {
        return DriverManager.getConnection(testUrl, testUser, testPassword);
    }

    private static Connection open(String url) throws SQLException {
        return DriverManager.getConnection(url, requiredEnvironment("MAINTENIX_TEST_DB_USER"),
                requiredEnvironment("MAINTENIX_TEST_DB_PASSWORD"));
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Set " + name + " to run PostgreSQL integration tests");
        }
        return value;
    }

    private record Fixture(Long requesterId, Long managerId, Long firstTechnicianId,
                           Long secondTechnicianId, Long equipmentId, Long requestId) {
    }
}
