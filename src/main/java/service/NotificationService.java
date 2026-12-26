package service;

import entity.Notification;
import entity.User;
import enums.RoleName;
import java.util.List;
import repository.NotificationRepository;
import repository.UserRepository;
import util.Db;

public class NotificationService {
    private final NotificationRepository notifications = new NotificationRepository();
    private final UserRepository users = new UserRepository();

    /** Must run inside a unit of work (called from other services). */
    public void notifyUser(User user, String title, String message) {
        notifyUser(user, title, message, null);
    }

    /** Must run inside a unit of work (called from other services). */
    public void notifyUser(User user, String title, String message, String targetPath) {
        if (user != null) {
            notifications.save(new Notification(user, title, message, targetPath));
        }
    }

    public void notifyManagers(String title, String message) {
        notifyManagers(title, message, null);
    }

    public void notifyManagers(String title, String message, String targetPath) {
        for (User u : users.findEnabledByRoles(RoleName.ADMIN, RoleName.MANAGER)) {
            notifications.save(new Notification(u, title, message, targetPath));
        }
    }

    public List<Notification> listFor(Long userId) {
        return Db.read(() -> notifications.findByUser(userId, 100));
    }

    public List<Notification> after(Long userId, Long afterId, int max) {
        return Db.read(() -> notifications.findAfter(userId, afterId, max));
    }

    public long latestId(Long userId) {
        Long latest = Db.read(() -> notifications.latestId(userId));
        return latest == null ? 0L : latest;
    }

    public long unreadCount(Long userId) {
        return Db.read(() -> notifications.countUnread(userId));
    }

    public void markAllRead(Long userId) {
        Db.tx(() -> notifications.markAllRead(userId));
    }
}
