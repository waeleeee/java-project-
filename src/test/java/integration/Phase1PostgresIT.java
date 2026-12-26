package integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.InterventionService;
import util.ConflictException;

class Phase1PostgresIT {
    private static final String ACTIVE_INTERVENTION_CONSTRAINT =
            "uq_interventions_one_active_per_request";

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
                "INSERT INTO users(username, email, password, first_name, last_name, role) "
                        + "VALUES (?, ?, 'integration-test-only', ?, 'Test', ?) RETURNING id")) {
            insert.setString(1, "phase1-" + label + "-" + suffix);
            insert.setString(2, "phase1-" + label + "-" + suffix + "@example.test");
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
                "INSERT INTO equipment(name, status, location) VALUES (?, 'OPERATIONAL', 'Integration test') "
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
