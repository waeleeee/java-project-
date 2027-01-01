package repository;

import entity.MaintenanceRequest;
import enums.Priority;
import enums.RequestStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public class MaintenanceRequestRepository extends AbstractRepository<MaintenanceRequest> {
    public MaintenanceRequestRepository() {
        super(MaintenanceRequest.class);
    }

    /** Any filter may be null. requesterId / technicianId restrict visibility; technicians also see what they reported. */
    public List<MaintenanceRequest> search(Long requesterId, Long technicianId, RequestStatus status,
                                           Priority priority, String q) {
        StringBuilder jpql = new StringBuilder("SELECT r FROM MaintenanceRequest r WHERE 1=1");
        if (requesterId != null) {
            jpql.append(" AND r.requester.id = :rid");
        }
        if (technicianId != null) {
            jpql.append(" AND (r.assignedTechnicianId = :tid OR r.requester.id = :tid)");
        }
        if (status != null) {
            jpql.append(" AND r.status = :st");
        }
        if (priority != null) {
            jpql.append(" AND r.priority = :pr");
        }
        if (q != null && !q.isBlank()) {
            jpql.append(" AND (LOWER(r.title) LIKE :q OR LOWER(r.equipment.name) LIKE :q)");
        }
        jpql.append(" ORDER BY r.createdAt DESC");
        var query = em().createQuery(jpql.toString(), MaintenanceRequest.class);
        if (requesterId != null) query.setParameter("rid", requesterId);
        if (technicianId != null) query.setParameter("tid", technicianId);
        if (status != null) query.setParameter("st", status);
        if (priority != null) query.setParameter("pr", priority);
        if (q != null && !q.isBlank()) query.setParameter("q", "%" + q.trim().toLowerCase() + "%");
        return query.getResultList();
    }

    public List<MaintenanceRequest> findByEquipment(Long equipmentId) {
        return em().createQuery("SELECT r FROM MaintenanceRequest r WHERE r.equipment.id = :id ORDER BY r.createdAt DESC",
                MaintenanceRequest.class).setParameter("id", equipmentId).getResultList();
    }

    public boolean existsPreventiveRequest(Long planId, LocalDate dueDate) {
        return em().createQuery("SELECT COUNT(r) FROM MaintenanceRequest r "
                        + "WHERE r.preventivePlan.id = :planId AND r.preventiveDueDate = :dueDate", Long.class)
                .setParameter("planId", planId)
                .setParameter("dueDate", dueDate)
                .getSingleResult() > 0;
    }

    public List<MaintenanceRequest> findApprovedForPlanning(int limit) {
        return em().createQuery("SELECT r FROM MaintenanceRequest r WHERE r.status = :status "
                        + "ORDER BY CASE r.priority WHEN enums.Priority.CRITICAL THEN 0 WHEN enums.Priority.HIGH THEN 1 "
                        + "WHEN enums.Priority.MEDIUM THEN 2 ELSE 3 END, r.createdAt", MaintenanceRequest.class)
                .setParameter("status", RequestStatus.APPROVED)
                .setMaxResults(limit)
                .getResultList();
    }

    public List<MaintenanceRequest> findOverdueUnalerted(LocalDateTime now, int limit) {
        return em().createQuery("SELECT r FROM MaintenanceRequest r WHERE r.slaDueAt < :now "
                        + "AND r.slaAlertedAt IS NULL "
                        + "AND r.status NOT IN :finalStatuses ORDER BY r.slaDueAt, r.id",
                        MaintenanceRequest.class)
                .setParameter("now", now)
                .setParameter("finalStatuses", List.of(RequestStatus.COMPLETED, RequestStatus.REJECTED,
                        RequestStatus.CANCELLED))
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .setMaxResults(limit)
                .getResultList();
    }

    public long countOverdue(LocalDateTime now, Long requesterId, Long technicianId) {
        StringBuilder jpql = new StringBuilder("SELECT COUNT(r) FROM MaintenanceRequest r "
                + "WHERE r.slaDueAt < :now AND r.status NOT IN :finalStatuses");
        if (requesterId != null) jpql.append(" AND r.requester.id = :requesterId");
        if (technicianId != null) jpql.append(" AND r.assignedTechnicianId = :technicianId");
        var query = em().createQuery(jpql.toString(), Long.class)
                .setParameter("now", now)
                .setParameter("finalStatuses", List.of(RequestStatus.COMPLETED, RequestStatus.REJECTED,
                        RequestStatus.CANCELLED));
        if (requesterId != null) query.setParameter("requesterId", requesterId);
        if (technicianId != null) query.setParameter("technicianId", technicianId);
        return query.getSingleResult();
    }

    public void recalculateSlaDueDates(Map<Priority, Integer> slaHours) {
        for (Map.Entry<Priority, Integer> entry : slaHours.entrySet()) {
            em().createNativeQuery("UPDATE maintenance_requests SET sla_due_at = created_at "
                            + "+ (? * INTERVAL '1 hour'), sla_alerted_at = NULL, "
                            + "updated_at = CURRENT_TIMESTAMP, version = version + 1 WHERE priority = ?")
                    .setParameter(1, entry.getValue())
                    .setParameter(2, entry.getKey().name())
                    .executeUpdate();
        }
    }
}
