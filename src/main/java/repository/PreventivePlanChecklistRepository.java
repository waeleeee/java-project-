package repository;

import entity.PreventivePlanChecklistItem;
import java.util.List;

public class PreventivePlanChecklistRepository extends AbstractRepository<PreventivePlanChecklistItem> {
    public PreventivePlanChecklistRepository() {
        super(PreventivePlanChecklistItem.class);
    }

    public List<PreventivePlanChecklistItem> findForPlan(Long planId) {
        return em().createQuery("SELECT c FROM PreventivePlanChecklistItem c "
                        + "WHERE c.plan.id = :planId ORDER BY c.position, c.id",
                        PreventivePlanChecklistItem.class)
                .setParameter("planId", planId)
                .getResultList();
    }

    public List<PreventivePlanChecklistItem> findForPlans(List<Long> planIds) {
        if (planIds.isEmpty()) {
            return List.of();
        }
        return em().createQuery("SELECT c FROM PreventivePlanChecklistItem c "
                        + "WHERE c.plan.id IN :planIds ORDER BY c.plan.id, c.position, c.id",
                        PreventivePlanChecklistItem.class)
                .setParameter("planIds", planIds)
                .getResultList();
    }

    public void deleteForPlan(Long planId) {
        em().createQuery("DELETE FROM PreventivePlanChecklistItem c WHERE c.plan.id = :planId")
                .setParameter("planId", planId)
                .executeUpdate();
    }
}
