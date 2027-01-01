package repository;

import entity.Equipment;
import entity.EquipmentPhoto;
import enums.EquipmentStatus;
import jakarta.persistence.LockModeType;
import java.util.List;

public class EquipmentRepository extends AbstractRepository<Equipment> {
    public EquipmentRepository() {
        super(Equipment.class);
    }

    public List<Equipment> search(String q, EquipmentStatus status) {
        StringBuilder jpql = new StringBuilder("SELECT e FROM Equipment e WHERE 1=1");
        if (q != null && !q.isBlank()) {
            jpql.append(" AND (LOWER(e.name) LIKE :q OR LOWER(e.serialNumber) LIKE :q OR LOWER(e.location) LIKE :q)");
        }
        if (status != null) {
            jpql.append(" AND e.status = :s");
        }
        jpql.append(" ORDER BY e.name");
        var query = em().createQuery(jpql.toString(), Equipment.class);
        if (q != null && !q.isBlank()) {
            query.setParameter("q", "%" + q.trim().toLowerCase() + "%");
        }
        if (status != null) {
            query.setParameter("s", status);
        }
        return query.getResultList();
    }

    public long countByStatus(EquipmentStatus status) {
        return em().createQuery("SELECT COUNT(e) FROM Equipment e WHERE e.status = :s", Long.class)
                .setParameter("s", status).getSingleResult();
    }

    public long countRequests(Long equipmentId) {
        return em().createQuery("SELECT COUNT(r) FROM MaintenanceRequest r WHERE r.equipment.id = :id", Long.class)
                .setParameter("id", equipmentId).getSingleResult();
    }

    public Equipment findByIdForUpdate(Long id) {
        Equipment found = em().find(Equipment.class, id);
        if (found != null) {
            em().refresh(found, LockModeType.PESSIMISTIC_WRITE);
        }
        return found;
    }

    public EquipmentPhoto findPhoto(Long equipmentId) {
        return equipmentId == null ? null : em().find(EquipmentPhoto.class, equipmentId);
    }

    public void savePhoto(EquipmentPhoto photo) {
        em().merge(photo);
    }

    public void deletePhoto(Long equipmentId) {
        em().remove(findPhoto(equipmentId));
    }

    public boolean serialExists(String serial, Long excludeId) {
        return em().createQuery("SELECT COUNT(e) FROM Equipment e WHERE LOWER(e.serialNumber) = :s AND e.id <> :id",
                Long.class).setParameter("s", serial.toLowerCase()).setParameter("id", excludeId == null ? -1L : excludeId)
                .getSingleResult() > 0;
    }
}
