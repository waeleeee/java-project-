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
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import enums.Priority;
import enums.RequestStatus;

@Entity
@Table(name = "maintenance_requests")
public class MaintenanceRequest extends BaseEntity {

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private RequestStatus status;

    @Column(name = "assigned_technician_id")
    private Long assignedTechnicianId;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "sla_due_at", nullable = false)
    private LocalDateTime slaDueAt;

    @Column(name = "sla_alerted_at")
    private LocalDateTime slaAlertedAt;

    public MaintenanceRequest() {
        this.status = RequestStatus.NEW;
        this.priority = Priority.MEDIUM;
    }

    public MaintenanceRequest(String title, String description, Equipment equipment, User requester, Priority priority) {
        this.title = title;
        this.description = description;
        this.equipment = equipment;
        this.requester = requester;
        this.priority = priority;
        this.status = RequestStatus.NEW;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Equipment getEquipment() { return equipment; }
    public void setEquipment(Equipment equipment) { this.equipment = equipment; }

    public User getRequester() { return requester; }
    public void setRequester(User requester) { this.requester = requester; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }

    public RequestStatus getStatus() { return status; }
    public void setStatus(RequestStatus status) { this.status = status; }

    public Long getAssignedTechnicianId() { return assignedTechnicianId; }
    public void setAssignedTechnicianId(Long assignedTechnicianId) { this.assignedTechnicianId = assignedTechnicianId; }

    public int getVersion() { return version; }

    public LocalDateTime getSlaDueAt() { return slaDueAt; }
    public void setSlaDueAt(LocalDateTime slaDueAt) { this.slaDueAt = slaDueAt; }

    public LocalDateTime getSlaAlertedAt() { return slaAlertedAt; }
    public void setSlaAlertedAt(LocalDateTime slaAlertedAt) { this.slaAlertedAt = slaAlertedAt; }

    public String getSlaDueAtText() { return util.Dates.format(slaDueAt); }

    public boolean isSlaOverdue() {
        return slaDueAt != null && slaDueAt.isBefore(LocalDateTime.now())
                && status != RequestStatus.COMPLETED && status != RequestStatus.REJECTED
                && status != RequestStatus.CANCELLED;
    }
}