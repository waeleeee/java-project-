package integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import enums.Priority;
import java.io.ByteArrayOutputStream;
import java.io.StringWriter;
import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.ReportFilter;
import service.ReportService;

class Phase4ReportingPostgresIT {
    private String url;
    private String user;
    private String password;
    private Long technicianId;
    private Long requesterId;
    private Long managerId;
    private Long equipmentId;
    private Long planId;
    private String completedRequestTitle;

    @BeforeEach
    void createFixture() throws SQLException {
        url = requiredEnvironment("MAINTENIX_TEST_DB_URL");
        user = requiredEnvironment("MAINTENIX_TEST_DB_USER");
        password = requiredEnvironment("MAINTENIX_TEST_DB_PASSWORD");
        String database = URI.create(url.substring("jdbc:".length())).getPath().substring(1);
        if (!database.matches("maintenix_phase1_it_[A-Za-z0-9_]+")
                || database.equalsIgnoreCase("maintenix")) {
            throw new IllegalStateException("Reporting integration tests require the isolated test database");
        }
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO roles(name) VALUES ('ADMIN'),('TECHNICIAN'),('EMPLOYEE') "
                    + "ON CONFLICT (name) DO NOTHING");
            managerId = insertUser(connection, "report-admin", "ADMIN");
            technicianId = insertUser(connection, "report-tech", "TECHNICIAN");
            requesterId = insertUser(connection, "report-requester", "EMPLOYEE");
            equipmentId = insertEquipment(connection);
            planId = insertPlan(connection);
            completedRequestTitle = "Critical \"bearing\" failure " + UUID.randomUUID();
            insertCompletedCorrectiveRequest(connection);
            insertInvalidDurationCorrectiveRequest(connection);
            insertPreventiveRequest(connection);
            for (int i = 0; i < 28; i++) {
                insertOpenRequest(connection, "LOW", "Pagination fixture " + i);
            }
        }
    }

    @Test
    void databaseReportFiltersAggregatesTrendsAndExportsUseTheSelectedRecords() throws Exception {
        LocalDate today = LocalDate.now();
        ReportFilter filter = new ReportFilter(today, today, equipmentId, "Reporting Bay",
                technicianId, Priority.CRITICAL);
        ReportService reports = new ReportService();
        ReportService.ReportData report = reports.report(filter, 1);

        assertEquals(1, report.getTotalRequests());
        assertEquals(0, report.getMetrics().getBacklog());
        assertEquals(1, report.getMetrics().getCorrectiveRequests());
        assertEquals(1, report.getMetrics().getFailures());
        assertEquals(100.0, report.getMetrics().getSlaCompliancePercent());
        assertEquals(60.0, report.getMetrics().getMttrMinutes());
        assertEquals(30.0, report.getMetrics().getResponseMinutes());
        assertEquals(1.0, report.getMetrics().getDowntimeHours());
        assertEquals(1, report.getEquipmentMetrics().size());
        assertEquals(1, report.getEquipmentMetrics().get(0).getFailures());
        assertEquals(1.0, report.getEquipmentMetrics().get(0).getDowntimeHours());
        assertTrue(report.getMetrics().getTechnicianUtilizationPercent() > 0);

        ReportFilter multiDayFilter = new ReportFilter(today.minusDays(1), today, equipmentId,
                "Reporting Bay", technicianId, null);
        ReportService.ReportData validTimes = reports.report(multiDayFilter, 1);
        assertEquals(60.0, validTimes.getMetrics().getMttrMinutes());
        assertEquals(30.0, validTimes.getMetrics().getResponseMinutes());
        assertEquals(1.0, validTimes.getMetrics().getDowntimeHours());
        assertEquals(1.0, validTimes.getEquipmentMetrics().get(0).getDowntimeHours());

        StringWriter csv = new StringWriter();
        reports.writeCsv(csv, filter);
        assertTrue(csv.toString().contains("Request ID"));
        assertTrue(csv.toString().contains(completedRequestTitle.replace("\"", "\"\"")));

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        reports.writePdf(pdf, filter);
        assertTrue(new String(pdf.toByteArray(), 0, 5, java.nio.charset.StandardCharsets.US_ASCII)
                .startsWith("%PDF-"));
        try (PDDocument document = Loader.loadPDF(pdf.toByteArray())) {
            assertTrue(document.getNumberOfPages() > 0);
        }
    }

    @Test
    void reportDrillDownUsesDatabasePagesAndV7IndexesArePresent() throws SQLException {
        ReportService reports = new ReportService();
        ReportFilter filter = new ReportFilter(LocalDate.now(), LocalDate.now(), equipmentId,
                null, null, null);
        ReportService.ReportData first = reports.report(filter, 1);
        ReportService.ReportData second = reports.report(filter, 2);

        assertEquals(30, first.getTotalRequests());
        assertEquals(2, first.getTotalPages());
        assertEquals(25, first.getRequests().size());
        assertEquals(5, second.getRequests().size());
        assertTrue(first.getRequests().get(0).getCreatedAt()
                .isAfter(second.getRequests().get(0).getCreatedAt()));
        try (Connection connection = open(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM pg_indexes "
                     + "WHERE schemaname = 'public' AND indexname IN "
                     + "('idx_requests_created_at_id', 'idx_interventions_scheduled_report', "
                     + "'idx_interventions_completed_request', 'idx_interventions_request_started')")) {
            assertTrue(result.next());
            assertEquals(4, result.getInt(1));
        }
    }

    private Long insertUser(Connection connection, String label, String role) throws SQLException {
        String suffix = UUID.randomUUID().toString().substring(0, 12);
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO users(username, email, password, first_name, last_name, role) "
                        + "VALUES (?, ?, 'integration-test-only', ?, 'Report', ?) RETURNING id")) {
            insert.setString(1, "phase4-" + label + "-" + suffix);
            insert.setString(2, "phase4-" + label + "-" + suffix + "@example.test");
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
                "INSERT INTO equipment(name, status, location) "
                        + "VALUES ('Reporting fixture equipment', 'OPERATIONAL', 'Reporting Bay') RETURNING id")) {
            try (ResultSet result = insert.executeQuery()) {
                assertTrue(result.next());
                return result.getLong(1);
            }
        }
    }

    private Long insertPlan(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO preventive_maintenance_plans(name, equipment_id, created_by_id, frequency_days, "
                        + "estimated_duration_minutes, next_due_date, active) "
                        + "VALUES ('Reporting plan', ?, ?, 30, 90, CURRENT_DATE + 30, TRUE) RETURNING id")) {
            insert.setLong(1, equipmentId);
            insert.setLong(2, managerId);
            try (ResultSet result = insert.executeQuery()) {
                assertTrue(result.next());
                return result.getLong(1);
            }
        }
    }

    private Long insertCompletedCorrectiveRequest(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO maintenance_requests(title, description, equipment_id, requester_id, priority, status, "
                        + "created_at, sla_due_at) VALUES (?, 'report fixture', ?, ?, 'CRITICAL', 'COMPLETED', "
                        + "CURRENT_DATE + INTERVAL '12 hours', CURRENT_DATE + INTERVAL '14 hours') RETURNING id")) {
            insert.setString(1, completedRequestTitle);
            insert.setLong(2, equipmentId);
            insert.setLong(3, requesterId);
            try (ResultSet result = insert.executeQuery()) {
                assertTrue(result.next());
                long requestId = result.getLong(1);
                try (PreparedStatement intervention = connection.prepareStatement(
                        "INSERT INTO interventions(maintenance_request_id, technician_id, assigned_by_id, priority, "
                                + "scheduled_date, estimated_duration_minutes, start_date, completion_date, status) "
                                + "VALUES (?, ?, ?, 'CRITICAL', CURRENT_DATE + INTERVAL '12 hours', 120, "
                                + "CURRENT_DATE + INTERVAL '12 hours 30 minutes', "
                                + "CURRENT_DATE + INTERVAL '13 hours 30 minutes', "
                                + "'COMPLETED')")) {
                    intervention.setLong(1, requestId);
                    intervention.setLong(2, technicianId);
                    intervention.setLong(3, managerId);
                    intervention.executeUpdate();
                }
                return requestId;
            }
        }
    }

    private void insertInvalidDurationCorrectiveRequest(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO maintenance_requests(title, description, equipment_id, requester_id, priority, status, "
                        + "created_at, sla_due_at) VALUES ('Invalid timestamp fixture', 'report fixture', ?, ?, "
                        + "'HIGH', 'COMPLETED', CURRENT_DATE - INTERVAL '1 day' + INTERVAL '12 hours', "
                        + "CURRENT_DATE - INTERVAL '1 day' + INTERVAL '15 hours') RETURNING id")) {
            insert.setLong(1, equipmentId);
            insert.setLong(2, requesterId);
            try (ResultSet result = insert.executeQuery()) {
                assertTrue(result.next());
                long requestId = result.getLong(1);
                try (PreparedStatement intervention = connection.prepareStatement(
                        "INSERT INTO interventions(maintenance_request_id, technician_id, assigned_by_id, priority, "
                                + "scheduled_date, estimated_duration_minutes, start_date, completion_date, status) "
                                + "VALUES (?, ?, ?, 'HIGH', CURRENT_DATE - INTERVAL '1 day' + INTERVAL '11 hours', "
                                + "120, CURRENT_DATE - INTERVAL '1 day' + INTERVAL '11 hours', "
                                + "CURRENT_DATE - INTERVAL '1 day' + INTERVAL '10 hours', 'COMPLETED')")) {
                    intervention.setLong(1, requestId);
                    intervention.setLong(2, technicianId);
                    intervention.setLong(3, managerId);
                    intervention.executeUpdate();
                }
            }
        }
    }

    private void insertPreventiveRequest(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO maintenance_requests(title, description, equipment_id, requester_id, priority, status, "
                        + "preventive_plan_id, preventive_due_date, preventive_duration_minutes) "
                        + "VALUES ('Preventive report fixture', 'report fixture', ?, ?, 'MEDIUM', 'NEW', ?, "
                        + "CURRENT_DATE, 90)")) {
            insert.setLong(1, equipmentId);
            insert.setLong(2, requesterId);
            insert.setLong(3, planId);
            insert.executeUpdate();
        }
    }

    private void insertOpenRequest(Connection connection, String priority, String title) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO maintenance_requests(title, description, equipment_id, requester_id, priority, status) "
                        + "VALUES (?, 'pagination fixture', ?, ?, ?, 'NEW')")) {
            insert.setString(1, title + " " + UUID.randomUUID());
            insert.setLong(2, equipmentId);
            insert.setLong(3, requesterId);
            insert.setString(4, priority);
            insert.executeUpdate();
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
