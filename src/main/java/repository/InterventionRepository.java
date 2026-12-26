package repository;

import entity.Intervention;
import enums.RequestStatus;
import java.util.List;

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

    public long countOpenForTechnician(Long technicianId) {
        return em().createQuery("SELECT COUNT(i) FROM Intervention i WHERE i.technician.id = :t AND i.status IN :open",
                Long.class).setParameter("t", technicianId)
                .setParameter("open", List.of(RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS)).getSingleResult();
    }
}
