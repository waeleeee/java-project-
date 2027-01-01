package entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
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

    @Column(name = "review_reason", length = 500)
    private String reviewReason;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "preventive_plan_id")
    private PreventiveMaintenancePlan preventivePlan;

    @Column(name = "preventive_due_date")
    private LocalDate preventiveDueDate;

    @Column(name = "preventive_duration_minutes")
    private Integer preventiveDurationMinutes;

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

    public String getReviewReason() { return reviewReason; }
    public void setReviewReason(String reviewReason) { this.reviewReason = reviewReason; }

    public RequestStatus getStatus() { return status; }
    public void setStatus(RequestStatus status) { this.status = status; }

    public Long getAssignedTechnicianId() { return assignedTechnicianId; }
    public void setAssignedTechnicianId(Long assignedTechnicianId) { this.assignedTechnicianId = assignedTechnicianId; }

    public int getVersion() { return version; }

    public LocalDateTime getSlaDueAt() { return slaDueAt; }
    public void setSlaDueAt(LocalDateTime slaDueAt) { this.slaDueAt = slaDueAt; }

    public LocalDateTime getSlaAlertedAt() { return slaAlertedAt; }
    public void setSlaAlertedAt(LocalDateTime slaAlertedAt) { this.slaAlertedAt = slaAlertedAt; }

    public PreventiveMaintenancePlan getPreventivePlan() { return preventivePlan; }
    public void setPreventivePlan(PreventiveMaintenancePlan preventivePlan) { this.preventivePlan = preventivePlan; }

    public LocalDate getPreventiveDueDate() { return preventiveDueDate; }
    public void setPreventiveDueDate(LocalDate preventiveDueDate) { this.preventiveDueDate = preventiveDueDate; }
    public String getPreventiveDueDateText() {
        return preventiveDueDate == null ? "" : preventiveDueDate.toString();
    }

    public Integer getPreventiveDurationMinutes() { return preventiveDurationMinutes; }
    public void setPreventiveDurationMinutes(Integer preventiveDurationMinutes) {
        this.preventiveDurationMinutes = preventiveDurationMinutes;
    }

    public boolean isPreventive() { return preventivePlan != null; }

    public String getSlaDueAtText() { return util.Dates.format(slaDueAt); }

    public boolean isSlaOverdue() {
        return slaDueAt != null && slaDueAt.isBefore(LocalDateTime.now())
                && status != RequestStatus.COMPLETED && status != RequestStatus.REJECTED
                && status != RequestStatus.CANCELLED;
    }
}