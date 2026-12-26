package entity;

import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import enums.RequestStatus;

@Entity
@Table(name = "notifications")
public class Notification extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    @Column(name = "target_path", length = 300)
    private String targetPath;

    @Column(name = "is_read", nullable = false)
    private boolean readFlag;

    public Notification() {
        this.readFlag = false;
    }

    public Notification(User user, String title, String message) {
        this(user, title, message, null);
    }

    public Notification(User user, String title, String message, String targetPath) {
        this.user = user;
        this.title = title;
        this.message = message;
        setTargetPath(targetPath);
        this.readFlag = false;
    }

    public Notification(String title, String message) {
        this.title = title;
        this.message = message;
        this.readFlag = false;
    }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getTargetPath() {
        return isValidTargetPath(targetPath) ? targetPath : null;
    }

    public void setTargetPath(String targetPath) {
        if (!isValidTargetPath(targetPath)) {
            throw new IllegalArgumentException("Notification target must be an internal request or intervention detail path");
        }
        this.targetPath = targetPath;
    }

    public boolean isRead() { return readFlag; }
    public void setRead(boolean read) { this.readFlag = read; }

    private static boolean isValidTargetPath(String targetPath) {
        return targetPath == null || targetPath.matches("^/(requests|interventions)/view\\?id=[1-9][0-9]*$");
    }
}