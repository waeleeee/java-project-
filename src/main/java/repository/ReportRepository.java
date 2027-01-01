package repository;

import entity.MaintenanceRequest;
import jakarta.persistence.Query;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import service.ReportFilter;
import service.ReportKpis;

public class ReportRepository {
    public static class EquipmentAggregate {
        private final Long equipmentId;
        private final String name;
        private final String location;
        private final long failures;
        private final double downtimeMinutes;

        public EquipmentAggregate(Long equipmentId, String name, String location, long failures, double downtimeMinutes) {
            this.equipmentId = equipmentId;
            this.name = name;
            this.location = location;
            this.failures = failures;
            this.downtimeMinutes = downtimeMinutes;
        }

        public Long getEquipmentId() { return equipmentId; }
        public String getName() { return name; }
        public String getLocation() { return location; }
        public long getFailures() { return failures; }
        public double getDowntimeHours() { return ReportKpis.downtimeHours(downtimeMinutes); }
    }

    public static class TechnicianSchedule {
        private final Long technicianId;
        private final long scheduledMinutes;

        public TechnicianSchedule(Long technicianId, long scheduledMinutes) {
            this.technicianId = technicianId;
            this.scheduledMinutes = scheduledMinutes;
        }

        public Long getTechnicianId() { return technicianId; }
        public long getScheduledMinutes() { return scheduledMinutes; }
    }

    public static class WorkloadCounts {
        private final Long technicianId;
        private final long open;
        private final long completed;

        public WorkloadCounts(Long technicianId, long open, long completed) {
            this.technicianId = technicianId;
            this.open = open;
            this.completed = completed;
        }

        public Long getTechnicianId() { return technicianId; }
        public long getOpen() { return open; }
        public long getCompleted() { return completed; }
    }

    public ReportKpis.Raw aggregates(ReportFilter filter) {
        String sql = "WITH cohort AS ("
                + "SELECT r.id, r.status, r.preventive_plan_id, r.sla_due_at, "
                + "(SELECT MAX(i.completion_date) FROM interventions i "
                + " WHERE i.maintenance_request_id = r.id AND i.status = 'COMPLETED') AS completed_at "
                + "FROM maintenance_requests r JOIN equipment e ON e.id = r.equipment_id WHERE ";
        StringBuilder statement = new StringBuilder(sql);
        appendRequestPredicates(statement, filter, true);
        statement.append(") SELECT ")
                .append("COUNT(*) FILTER (WHERE status NOT IN ('COMPLETED','REJECTED','CANCELLED')), ")
                .append("COUNT(*) FILTER (WHERE preventive_plan_id IS NOT NULL), ")
                .append("COUNT(*) FILTER (WHERE preventive_plan_id IS NULL), ")
                .append("COUNT(*) FILTER (WHERE status = 'COMPLETED' AND completed_at IS NOT NULL), ")
                .append("COUNT(*) FILTER (WHERE status = 'COMPLETED' AND completed_at IS NOT NULL ")
                .append("AND completed_at <= sla_due_at), ")
                .append("COALESCE((SELECT SUM(EXTRACT(EPOCH FROM (i.completion_date - i.start_date)) / 60) ")
                .append("FROM interventions i JOIN cohort c ON c.id = i.maintenance_request_id ")
                .append("WHERE c.preventive_plan_id IS NULL AND i.status = 'COMPLETED' AND i.start_date IS NOT NULL ")
                .append("AND i.completion_date IS NOT NULL AND i.completion_date >= i.start_date");
        if (filter.technicianId() != null) {
            statement.append(" AND i.technician_id = ?");
        }
        statement.append("), 0) FROM cohort");
        Query query = util.Db.em().createNativeQuery(statement.toString());
        int index = bindRequestPredicates(query, filter, 1, true);
        if (filter.technicianId() != null) {
            query.setParameter(index, filter.technicianId());
        }
        Object[] row = (Object[]) query.getSingleResult();
        return new ReportKpis.Raw(number(row[0]).longValue(), number(row[1]).longValue(),
                number(row[2]).longValue(), number(row[3]).longValue(), number(row[4]).longValue(),
                number(row[5]).doubleValue());
    }

    public Double averageMttrMinutes(ReportFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT AVG(EXTRACT(EPOCH FROM (i.completion_date - i.start_date)) / 60) "
                + "FROM interventions i JOIN maintenance_requests r ON r.id = i.maintenance_request_id "
                + "JOIN equipment e ON e.id = r.equipment_id WHERE i.status = 'COMPLETED' "
                + "AND r.preventive_plan_id IS NULL AND i.start_date IS NOT NULL "
                + "AND i.completion_date IS NOT NULL AND i.completion_date >= i.start_date AND ");
        appendRequestPredicates(sql, filter, false);
        if (filter.technicianId() != null) {
            sql.append(" AND i.technician_id = ?");
        }
        Query query = util.Db.em().createNativeQuery(sql.toString());
        int index = bindRequestPredicates(query, filter, 1, false);
        if (filter.technicianId() != null) {
            query.setParameter(index, filter.technicianId());
        }
        Object value = query.getSingleResult();
        return value == null ? null : number(value).doubleValue();
    }

    public Double averageResponseMinutes(ReportFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT AVG(EXTRACT(EPOCH FROM (started.first_start - r.created_at)) / 60) "
                + "FROM maintenance_requests r JOIN equipment e ON e.id = r.equipment_id "
                + "JOIN LATERAL (SELECT MIN(i.start_date) AS first_start FROM interventions i "
                + "WHERE i.maintenance_request_id = r.id AND i.start_date >= r.created_at");
        if (filter.technicianId() != null) {
            sql.append(" AND i.technician_id = ?");
        }
        sql.append(") started ON started.first_start IS NOT NULL WHERE ");
        appendRequestPredicates(sql, filter, false);
        Query query = util.Db.em().createNativeQuery(sql.toString());
        int index = 1;
        if (filter.technicianId() != null) {
            query.setParameter(index++, filter.technicianId());
        }
        bindRequestPredicates(query, filter, index, false);
        Object value = query.getSingleResult();
        return value == null ? null : number(value).doubleValue();
    }

    public List<EquipmentAggregate> equipmentBreakdown(ReportFilter filter, int offset, int limit) {
        StringBuilder sql = new StringBuilder("WITH cohort AS (SELECT r.id, r.equipment_id, r.preventive_plan_id "
                + "FROM maintenance_requests r JOIN equipment e ON e.id = r.equipment_id WHERE ");
        appendRequestPredicates(sql, filter, true);
        sql.append(") SELECT e.id, e.name, e.location, ")
                .append("COUNT(DISTINCT c.id) FILTER (WHERE c.preventive_plan_id IS NULL), ")
                .append("COALESCE(SUM(EXTRACT(EPOCH FROM (i.completion_date - i.start_date)) / 60) ")
                .append("FILTER (WHERE c.preventive_plan_id IS NULL), 0) ")
                .append("FROM cohort c JOIN equipment e ON e.id = c.equipment_id ")
                .append("LEFT JOIN interventions i ON i.maintenance_request_id = c.id ")
                .append("AND i.status = 'COMPLETED' AND i.start_date IS NOT NULL AND i.completion_date IS NOT NULL ")
                .append("AND i.completion_date >= i.start_date");
        if (filter.technicianId() != null) {
            sql.append(" AND i.technician_id = ?");
        }
        sql.append(" GROUP BY e.id, e.name, e.location ORDER BY 4 DESC, 5 DESC, e.id");
        Query query = util.Db.em().createNativeQuery(sql.toString());
        int index = bindRequestPredicates(query, filter, 1, true);
        if (filter.technicianId() != null) {
            query.setParameter(index, filter.technicianId());
        }
        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.setFirstResult(offset).setMaxResults(limit).getResultList();
        List<EquipmentAggregate> result = new ArrayList<>();
        for (Object[] row : rows) {
            result.add(new EquipmentAggregate(number(row[0]).longValue(), (String) row[1], (String) row[2],
                    number(row[3]).longValue(), number(row[4]).doubleValue()));
        }
        return result;
    }

    public Map<Long, Long> scheduledMinutesByTechnician(ReportFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT i.technician_id, SUM(i.estimated_duration_minutes) "
                + "FROM interventions i JOIN maintenance_requests r ON r.id = i.maintenance_request_id "
                + "JOIN equipment e ON e.id = r.equipment_id WHERE i.scheduled_date >= ? "
                + "AND i.scheduled_date < ? AND i.status IN ('ASSIGNED','IN_PROGRESS','COMPLETED')");
        appendScheduleFilters(sql, filter);
        sql.append(" GROUP BY i.technician_id");
        Query query = util.Db.em().createNativeQuery(sql.toString());
        int index = bindScheduleFilters(query, filter, 1);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : rows) {
            result.put(number(row[0]).longValue(), number(row[1]).longValue());
        }
        return result;
    }

    public List<WorkloadCounts> workloadCounts() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = util.Db.em().createNativeQuery(
                "SELECT technician_id, "
                        + "COUNT(*) FILTER (WHERE status IN ('ASSIGNED','IN_PROGRESS')), "
                        + "COUNT(*) FILTER (WHERE status = 'COMPLETED') "
                        + "FROM interventions GROUP BY technician_id")
                .getResultList();
        List<WorkloadCounts> result = new ArrayList<>();
        for (Object[] row : rows) {
            result.add(new WorkloadCounts(number(row[0]).longValue(),
                    number(row[1]).longValue(), number(row[2]).longValue()));
        }
        return result;
    }

    public long countRequests(ReportFilter filter) {
        StringBuilder jpql = new StringBuilder("SELECT COUNT(r) FROM MaintenanceRequest r WHERE ");
        appendJpqlRequestPredicates(jpql, filter);
        var query = util.Db.em().createQuery(jpql.toString(), Long.class);
        bindJpqlRequestPredicates(query, filter);
        return query.getSingleResult();
    }

    public List<MaintenanceRequest> findRequestPage(ReportFilter filter, int offset, int limit) {
        StringBuilder jpql = new StringBuilder("SELECT r FROM MaintenanceRequest r WHERE ");
        appendJpqlRequestPredicates(jpql, filter);
        jpql.append(" ORDER BY r.createdAt DESC, r.id DESC");
        var query = util.Db.em().createQuery(jpql.toString(), MaintenanceRequest.class);
        bindJpqlRequestPredicates(query, filter);
        return query.setFirstResult(offset).setMaxResults(limit).getResultList();
    }

    /** Interventions of these requests, oldest first. */
    public List<entity.Intervention> findWork(List<Long> requestIds) {
        return requestIds.isEmpty() ? List.of() : util.Db.em().createQuery("SELECT i FROM Intervention i "
                        + "WHERE i.maintenanceRequest.id IN :ids ORDER BY i.id", entity.Intervention.class)
                .setParameter("ids", requestIds).getResultList();
    }

    public List<String> locations() {
        return util.Db.em().createQuery("SELECT DISTINCT e.location FROM Equipment e "
                        + "WHERE e.location IS NOT NULL AND e.location <> '' ORDER BY e.location", String.class)
                .getResultList();
    }

    private static void appendRequestPredicates(StringBuilder sql, ReportFilter filter, boolean includeTechnicianExists) {
        sql.append("r.created_at >= ? AND r.created_at < ?");
        if (filter.equipmentId() != null) sql.append(" AND r.equipment_id = ?");
        if (filter.location() != null) sql.append(" AND e.location = ?");
        if (includeTechnicianExists && filter.technicianId() != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM interventions filter_i "
                    + "WHERE filter_i.maintenance_request_id = r.id AND filter_i.technician_id = ?)");
        }
        if (filter.priority() != null) sql.append(" AND r.priority = ?");
    }

    private static int bindRequestPredicates(Query query, ReportFilter filter, int index,
                                             boolean includeTechnicianExists) {
        query.setParameter(index++, Timestamp.valueOf(filter.startAt()));
        query.setParameter(index++, Timestamp.valueOf(filter.untilAt()));
        if (filter.equipmentId() != null) query.setParameter(index++, filter.equipmentId());
        if (filter.location() != null) query.setParameter(index++, filter.location());
        if (includeTechnicianExists && filter.technicianId() != null) {
            query.setParameter(index++, filter.technicianId());
        }
        if (filter.priority() != null) query.setParameter(index++, filter.priority().name());
        return index;
    }

    private static void appendScheduleFilters(StringBuilder sql, ReportFilter filter) {
        if (filter.equipmentId() != null) sql.append(" AND r.equipment_id = ?");
        if (filter.location() != null) sql.append(" AND e.location = ?");
        if (filter.priority() != null) sql.append(" AND r.priority = ?");
        if (filter.technicianId() != null) sql.append(" AND i.technician_id = ?");
    }

    private static int bindScheduleFilters(Query query, ReportFilter filter, int index) {
        query.setParameter(index++, Timestamp.valueOf(filter.startAt()));
        query.setParameter(index++, Timestamp.valueOf(filter.untilAt()));
        if (filter.equipmentId() != null) query.setParameter(index++, filter.equipmentId());
        if (filter.location() != null) query.setParameter(index++, filter.location());
        if (filter.priority() != null) query.setParameter(index++, filter.priority().name());
        if (filter.technicianId() != null) query.setParameter(index++, filter.technicianId());
        return index;
    }

    private static void appendJpqlRequestPredicates(StringBuilder jpql, ReportFilter filter) {
        jpql.append("r.createdAt >= :from AND r.createdAt < :until");
        if (filter.equipmentId() != null) jpql.append(" AND r.equipment.id = :equipmentId");
        if (filter.location() != null) jpql.append(" AND r.equipment.location = :location");
        if (filter.technicianId() != null) {
            jpql.append(" AND EXISTS (SELECT i.id FROM Intervention i "
                    + "WHERE i.maintenanceRequest.id = r.id AND i.technician.id = :technicianId)");
        }
        if (filter.priority() != null) jpql.append(" AND r.priority = :priority");
    }

    private static void bindJpqlRequestPredicates(jakarta.persistence.TypedQuery<?> query, ReportFilter filter) {
        query.setParameter("from", filter.startAt());
        query.setParameter("until", filter.untilAt());
        if (filter.equipmentId() != null) query.setParameter("equipmentId", filter.equipmentId());
        if (filter.location() != null) query.setParameter("location", filter.location());
        if (filter.technicianId() != null) query.setParameter("technicianId", filter.technicianId());
        if (filter.priority() != null) query.setParameter("priority", filter.priority());
    }

    private static Number number(Object value) {
        if (value instanceof Number number) {
            return number;
        }
        throw new IllegalStateException("Expected numeric database aggregate");
    }
}
