package repository;

import entity.MaintenanceRequest;
import enums.Priority;
import enums.RequestStatus;
import java.util.List;

public class MaintenanceRequestRepository extends AbstractRepository<MaintenanceRequest> {
    public MaintenanceRequestRepository() {
        super(MaintenanceRequest.class);
    }

    /** Any filter may be null. requesterId / technicianId restrict visibility. */
    public List<MaintenanceRequest> search(Long requesterId, Long technicianId, RequestStatus status,
                                           Priority priority, String q) {
        StringBuilder jpql = new StringBuilder("SELECT r FROM MaintenanceRequest r WHERE 1=1");
        if (requesterId != null) {
            jpql.append(" AND r.requester.id = :rid");
        }
        if (technicianId != null) {
            jpql.append(" AND r.assignedTechnicianId = :tid");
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
}
