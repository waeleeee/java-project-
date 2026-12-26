package repository;

import entity.Notification;
import java.util.List;

public class NotificationRepository extends AbstractRepository<Notification> {
    public NotificationRepository() {
        super(Notification.class);
    }

    public List<Notification> findByUser(Long userId, int max) {
        return em().createQuery("SELECT n FROM Notification n WHERE n.user.id = :u ORDER BY n.createdAt DESC, n.id DESC",
                Notification.class).setParameter("u", userId).setMaxResults(max).getResultList();
    }

    public List<Notification> findAfter(Long userId, Long afterId, int max) {
        return em().createQuery("SELECT n FROM Notification n WHERE n.user.id = :u AND n.id > :afterId ORDER BY n.id",
                Notification.class).setParameter("u", userId).setParameter("afterId", afterId)
                .setMaxResults(max).getResultList();
    }

    public Long latestId(Long userId) {
        return em().createQuery("SELECT MAX(n.id) FROM Notification n WHERE n.user.id = :u", Long.class)
                .setParameter("u", userId).getSingleResult();
    }

    public long countUnread(Long userId) {
        return em().createQuery("SELECT COUNT(n) FROM Notification n WHERE n.user.id = :u AND n.readFlag = false", Long.class)
                .setParameter("u", userId).getSingleResult();
    }

    public int markAllRead(Long userId) {
        return em().createQuery("UPDATE Notification n SET n.readFlag = true WHERE n.user.id = :u AND n.readFlag = false")
                .setParameter("u", userId).executeUpdate();
    }
}
