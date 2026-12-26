package entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.LocalDateTime;

@Entity
@Table(name = "maintenance_request_checklist_items",
        uniqueConstraints = @UniqueConstraint(columnNames = {"maintenance_request_id", "position"}))
public class MaintenanceRequestChecklistItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "maintenance_request_id", nullable = false)
    private MaintenanceRequest request;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "item_text", nullable = false, length = 500)
    private String itemText;

    @Column(name = "completed", nullable = false)
    private boolean completed;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "completed_by_id")
    private User completedBy;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    public MaintenanceRequest getRequest() { return request; }
    public void setRequest(MaintenanceRequest request) { this.request = request; }

    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }

    public String getItemText() { return itemText; }
    public void setItemText(String itemText) { this.itemText = itemText; }

    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getCompletedAtText() { return util.Dates.format(completedAt); }

    public User getCompletedBy() { return completedBy; }
    public void setCompletedBy(User completedBy) { this.completedBy = completedBy; }

    public int getVersion() { return version; }
}
