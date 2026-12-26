package repository;

import entity.MaintenanceHistory;
import java.util.List;

public class MaintenanceHistoryRepository extends AbstractRepository<MaintenanceHistory> {
    public MaintenanceHistoryRepository() {
        super(MaintenanceHistory.class);
    }

    public List<MaintenanceHistory> findByEquipment(Long equipmentId) {
        return em().createQuery("SELECT h FROM MaintenanceHistory h WHERE h.equipment.id = :id ORDER BY h.changedAt DESC, h.id DESC",
                MaintenanceHistory.class).setParameter("id", equipmentId).getResultList();
    }

    public List<MaintenanceHistory> findRecent(int max) {
        return em().createQuery("SELECT h FROM MaintenanceHistory h ORDER BY h.changedAt DESC, h.id DESC",
                MaintenanceHistory.class).setMaxResults(max).getResultList();
    }

    public List<MaintenanceHistory> findByIntervention(Long interventionId) {
        return em().createQuery("SELECT h FROM MaintenanceHistory h WHERE h.intervention.id = :id "
                        + "ORDER BY h.changedAt DESC, h.id DESC", MaintenanceHistory.class)
                .setParameter("id", interventionId)
                .getResultList();
    }

    public void deleteByEquipment(Long equipmentId) {
        em().createQuery("DELETE FROM MaintenanceHistory h WHERE h.equipment.id = :id").setParameter("id", equipmentId)
                .executeUpdate();
    }
}
