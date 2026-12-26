package repository;

import entity.PreventiveMaintenancePlan;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;

public class PreventiveMaintenancePlanRepository extends AbstractRepository<PreventiveMaintenancePlan> {
    public PreventiveMaintenancePlanRepository() {
        super(PreventiveMaintenancePlan.class);
    }

    public List<PreventiveMaintenancePlan> findAllForManagement() {
        return em().createQuery("SELECT p FROM PreventiveMaintenancePlan p "
                        + "ORDER BY p.active DESC, p.nextDueDate, p.id", PreventiveMaintenancePlan.class)
                .getResultList();
    }

    public List<PreventiveMaintenancePlan> findDueForUpdate(LocalDate today, int limit) {
        return em().createQuery("SELECT p FROM PreventiveMaintenancePlan p "
                        + "WHERE p.active = TRUE AND p.nextDueDate <= :today "
                        + "ORDER BY p.nextDueDate, p.id", PreventiveMaintenancePlan.class)
                .setParameter("today", today)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .setMaxResults(limit)
                .getResultList();
    }
}
