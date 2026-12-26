package repository;

import entity.MaintenanceRequestChecklistItem;
import java.util.List;

public class MaintenanceRequestChecklistRepository extends AbstractRepository<MaintenanceRequestChecklistItem> {
    public MaintenanceRequestChecklistRepository() {
        super(MaintenanceRequestChecklistItem.class);
    }

    public List<MaintenanceRequestChecklistItem> findForRequest(Long requestId) {
        return em().createQuery("SELECT c FROM MaintenanceRequestChecklistItem c "
                        + "WHERE c.request.id = :requestId ORDER BY c.position, c.id",
                        MaintenanceRequestChecklistItem.class)
                .setParameter("requestId", requestId)
                .getResultList();
    }

    public long countForRequest(Long requestId) {
        return em().createQuery("SELECT COUNT(c) FROM MaintenanceRequestChecklistItem c "
                        + "WHERE c.request.id = :requestId", Long.class)
                .setParameter("requestId", requestId)
                .getSingleResult();
    }

    public long countIncompleteForRequest(Long requestId) {
        return em().createQuery("SELECT COUNT(c) FROM MaintenanceRequestChecklistItem c "
                        + "WHERE c.request.id = :requestId AND c.completed = FALSE", Long.class)
                .setParameter("requestId", requestId)
                .getSingleResult();
    }
}
