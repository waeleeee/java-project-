package repository;

import entity.Intervention;
import enums.RequestStatus;
import enums.Priority;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class InterventionRepository extends AbstractRepository<Intervention> {
    public InterventionRepository() {
        super(Intervention.class);
    }

    public List<Intervention> findFiltered(Long technicianId, RequestStatus status) {
        StringBuilder jpql = new StringBuilder("SELECT i FROM Intervention i WHERE 1=1");
        if (technicianId != null) {
            jpql.append(" AND i.technician.id = :tid");
        }
        if (status != null) {
            jpql.append(" AND i.status = :st");
        }
        jpql.append(" ORDER BY i.createdAt DESC");
        var query = em().createQuery(jpql.toString(), Intervention.class);
        if (technicianId != null) query.setParameter("tid", technicianId);
        if (status != null) query.setParameter("st", status);
        return query.getResultList();
    }

    public List<Intervention> findByRequest(Long requestId) {
        return em().createQuery("SELECT i FROM Intervention i WHERE i.maintenanceRequest.id = :id ORDER BY i.createdAt DESC",
                Intervention.class).setParameter("id", requestId).getResultList();
    }

    public List<Intervention> findCalendarEvents(Long technicianId, Long equipmentId, Priority priority,
                                                  LocalDateTime from, LocalDateTime until, int limit) {
        StringBuilder jpql = new StringBuilder("SELECT i FROM Intervention i WHERE i.scheduledDate < :until "
                + "AND i.plannedEndDate > :from");
        if (technicianId != null) jpql.append(" AND i.technician.id = :technicianId");
        if (equipmentId != null) jpql.append(" AND i.maintenanceRequest.equipment.id = :equipmentId");
        if (priority != null) jpql.append(" AND i.maintenanceRequest.priority = :priority");
        jpql.append(" ORDER BY i.scheduledDate, i.id");
        var query = em().createQuery(jpql.toString(), Intervention.class)
                .setParameter("from", from).setParameter("until", until).setMaxResults(limit);
        if (technicianId != null) query.setParameter("technicianId", technicianId);
        if (equipmentId != null) query.setParameter("equipmentId", equipmentId);
        if (priority != null) query.setParameter("priority", priority);
        return query.getResultList();
    }

    public List<Intervention> findOverlappingBookings(Long technicianId, LocalDateTime from,
                                                       LocalDateTime until, Long excludedInterventionId) {
        StringBuilder jpql = new StringBuilder("SELECT i FROM Intervention i "
                + "WHERE i.technician.id = :technicianId "
                + "AND i.status IN :active AND i.scheduledDate < :until AND i.plannedEndDate > :from");
        if (excludedInterventionId != null) jpql.append(" AND i.id <> :excludedId");
        jpql.append(" ORDER BY i.scheduledDate, i.id");
        var query = em().createQuery(jpql.toString(), Intervention.class)
                .setParameter("technicianId", technicianId)
                .setParameter("active", List.of(RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS))
                .setParameter("from", from)
                .setParameter("until", until);
        if (excludedInterventionId != null) query.setParameter("excludedId", excludedInterventionId);
        return query.getResultList();
    }

    public Map<Long, Long> scheduledMinutesByTechnician(LocalDateTime from, LocalDateTime until) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em().createNativeQuery("SELECT technician_id, "
                        + "SUM(EXTRACT(EPOCH FROM (LEAST(planned_end_date, CAST(?2 AS TIMESTAMP)) "
                        + "- GREATEST(scheduled_date, CAST(?1 AS TIMESTAMP)))) / 60)::BIGINT "
                        + "FROM interventions WHERE status IN ('ASSIGNED', 'IN_PROGRESS') "
                        + "AND scheduled_date < CAST(?2 AS TIMESTAMP) "
                        + "AND planned_end_date > CAST(?1 AS TIMESTAMP) GROUP BY technician_id")
                .setParameter(1, from)
                .setParameter(2, until)
                .getResultList();
        return rows.stream().collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
    }

    public List<Intervention> findActiveForTechnician(Long technicianId) {
        return em().createQuery("SELECT i FROM Intervention i WHERE i.technician.id = :id AND i.status IN :open "
                        + "ORDER BY i.scheduledDate, i.id", Intervention.class)
                .setParameter("id", technicianId)
                .setParameter("open", List.of(RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS))
                .getResultList();
    }

    public boolean hasOtherInProgressForEquipment(Long equipmentId, Long interventionId) {
        return em().createQuery("SELECT COUNT(i) FROM Intervention i "
                        + "WHERE i.maintenanceRequest.equipment.id = :equipmentId "
                        + "AND i.id <> :interventionId AND i.status = :status", Long.class)
                .setParameter("equipmentId", equipmentId)
                .setParameter("interventionId", interventionId)
                .setParameter("status", RequestStatus.IN_PROGRESS)
                .getSingleResult() > 0;
    }

    /** Finished work on one machine, latest first. */
    public List<Intervention> findCompletedForEquipment(Long equipmentId, Long excludedInterventionId, int limit) {
        return em().createQuery("SELECT i FROM Intervention i WHERE i.maintenanceRequest.equipment.id = :equipmentId "
                        + "AND i.id <> :excludedId AND i.status = :done ORDER BY i.completionDate DESC, i.id DESC",
                        Intervention.class)
                .setParameter("equipmentId", equipmentId).setParameter("excludedId", excludedInterventionId)
                .setParameter("done", RequestStatus.COMPLETED).setMaxResults(limit).getResultList();
    }

    public long countOpenForTechnician(Long technicianId) {
        return em().createQuery("SELECT COUNT(i) FROM Intervention i WHERE i.technician.id = :t AND i.status IN :open",
                Long.class).setParameter("t", technicianId)
                .setParameter("open", List.of(RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS)).getSingleResult();
    }
}
