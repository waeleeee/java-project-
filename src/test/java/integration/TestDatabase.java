package integration;

import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/** Plain-JDBC fixtures shared by the integration tests. Refuses any database that is not an isolated test database. */
final class TestDatabase {
    private TestDatabase() {
    }

    static Connection open() throws SQLException {
        String url = environment("MAINTENIX_TEST_DB_URL");
        String name = URI.create(url.substring("jdbc:".length())).getPath().substring(1);
        if (!name.matches("maintenix_phase1_it_[A-Za-z0-9_]+")) {
            throw new IllegalStateException("Integration tests require an isolated test database, not " + name);
        }
        return DriverManager.getConnection(url, environment("MAINTENIX_TEST_DB_USER"),
                environment("MAINTENIX_TEST_DB_PASSWORD"));
    }

    private static String environment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be set for integration tests");
        }
        return value;
    }

    /** Runs an INSERT/UPDATE ... RETURNING or SELECT statement and returns the first column of the first row. */
    @SuppressWarnings("unchecked")
    static <T> T value(String sql, Object... parameters) throws SQLException {
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, parameters);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? (T) result.getObject(1) : null;
            }
        }
    }

    static int update(String sql, Object... parameters) throws SQLException {
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, parameters);
            return statement.executeUpdate();
        }
    }

    private static void bind(PreparedStatement statement, Object... parameters) throws SQLException {
        for (int i = 0; i < parameters.length; i++) {
            statement.setObject(i + 1, parameters[i]);
        }
    }

    static Long user(String role) throws SQLException {
        update("INSERT INTO roles(name) VALUES (?) ON CONFLICT (name) DO NOTHING", role);
        String name = role.toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 12);
        return value("INSERT INTO users(username, email, password, first_name, last_name, role) "
                + "VALUES (?, ?, 'integration-test-only', 'Test', ?, ?) RETURNING id", name, name + "@example.test", name, role);
    }

    static Long equipment(String status) throws SQLException {
        return value("INSERT INTO equipment(name, status, location) VALUES (?, ?, 'Integration bay') RETURNING id",
                "Machine " + UUID.randomUUID().toString().substring(0, 8), status);
    }

    static Long request(Long equipmentId, Long requesterId, String status, String priority) throws SQLException {
        return value("INSERT INTO maintenance_requests(title, description, equipment_id, requester_id, status, priority) "
                + "VALUES (?, 'Integration test request', ?, ?, ?, ?) RETURNING id",
                "Request " + UUID.randomUUID().toString().substring(0, 8), equipmentId, requesterId, status, priority);
    }

    /** Creates an intervention and moves its request to the matching status. */
    static Long intervention(Long requestId, Long technicianId, Long managerId, String status) throws SQLException {
        update("UPDATE maintenance_requests SET status = ?, assigned_technician_id = ? WHERE id = ?",
                status, technicianId, requestId);
        return value("INSERT INTO interventions(maintenance_request_id, technician_id, assigned_by_id, status, "
                + "scheduled_date, planned_end_date, start_date) VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, "
                + "CURRENT_TIMESTAMP + INTERVAL '2 hours', CASE WHEN ? = 'ASSIGNED' THEN NULL ELSE CURRENT_TIMESTAMP END) "
                + "RETURNING id", requestId, technicianId, managerId, status, status);
    }

    static Long equipmentType(int observationDays) throws SQLException {
        return value("INSERT INTO equipment_types(name, observation_days) VALUES (?, ?) RETURNING id",
                "Type " + UUID.randomUUID(), observationDays);
    }

    static Long equipment(String status, Long typeId) throws SQLException {
        Long id = equipment(status);
        update("UPDATE equipment SET equipment_type_id = ? WHERE id = ?", typeId, id);
        return id;
    }

    static Long named(String table, String extraColumn) throws SQLException {
        String name = table + " " + UUID.randomUUID();
        return extraColumn == null ? value("INSERT INTO " + table + "(name) VALUES (?) RETURNING id", name)
                : value("INSERT INTO " + table + "(name, " + extraColumn + ") VALUES (?, ?) RETURNING id", name, name);
    }

    /** Moves a completed repair into the past. Triggers are off for this connection only: real code cannot do this. */
    static void age(Long attemptId, int days) throws SQLException {
        try (Connection connection = open(); java.sql.Statement statement = connection.createStatement()) {
            statement.execute("SET session_replication_role = replica");
            statement.execute("UPDATE repair_attempts SET observation_ends_on = observation_ends_on - " + days
                    + " WHERE id = " + attemptId);
            statement.execute("UPDATE interventions SET completion_date = completion_date - INTERVAL '" + days
                    + " days' WHERE id = (SELECT intervention_id FROM repair_attempts WHERE id = " + attemptId + ")");
        }
    }
}
