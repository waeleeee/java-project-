package entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.persistence.Temporal;
import jakarta.persistence.Transient;
import java.time.LocalDateTime;
import enums.Priority;
import enums.RequestStatus;

@Entity
@Table(name = "interventions")
public class Intervention extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "maintenance_request_id", nullable = false)
    private MaintenanceRequest maintenanceRequest;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "technician_id", nullable = false)
    private User technician;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assigned_by_id")
    private User assignedBy;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "priority", nullable = false)
    private Priority priority;

    @Column(name = "work_performed", length = 1000)
    private String workPerformed;

    @Column(name = "progress_percent", nullable = false)
    private int progressPercent;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "scheduled_date")
    private LocalDateTime scheduledDate;

    @Column(name = "estimated_duration_minutes", nullable = false)
    private int estimatedDurationMinutes = 120;

    @Column(name = "planned_end_date")
    private LocalDateTime plannedEndDate;

    @Column(name = "start_date")
    private LocalDateTime startDate;

    @Column(name = "completion_date")
    private LocalDateTime completionDate;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "status", nullable = false)
    private RequestStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    /** Planned to have started, or to be finished, before now. */
    public boolean isLate() {
        LocalDateTime limit = status == RequestStatus.ASSIGNED ? scheduledDate
                : status == RequestStatus.IN_PROGRESS ? plannedEndDate : null;
        return limit != null && limit.isBefore(LocalDateTime.now());
    }

    public String getScheduledDay() { return util.Dates.friendly(scheduledDate, LocalDateTime.now()); }
    public String getPlannedEndDay() { return util.Dates.friendly(plannedEndDate, LocalDateTime.now()); }
    public String getStartDay() { return util.Dates.friendly(startDate, LocalDateTime.now()); }
    public String getCompletionDay() { return util.Dates.friendly(completionDate, LocalDateTime.now()); }
    public String getDurationText() { return util.Dates.duration(estimatedDurationMinutes); }

    public String getScheduledDateText() { return util.Dates.format(scheduledDate); }
    public String getPlannedEndDateText() { return util.Dates.format(plannedEndDate); }
    public String getStartDateText() { return util.Dates.format(startDate); }
    public String getCompletionDateText() { return util.Dates.format(completionDate); }

    public Intervention() {
        this.status = RequestStatus.ASSIGNED;
        this.progressPercent = 0;
    }

    public Intervention(MaintenanceRequest maintenanceRequest, User technician, Priority priority) {
        this.maintenanceRequest = maintenanceRequest;
        this.technician = technician;
        this.priority = priority;
        this.status = RequestStatus.ASSIGNED;
    }

    public MaintenanceRequest getMaintenanceRequest() { return maintenanceRequest; }
    public void setMaintenanceRequest(MaintenanceRequest maintenanceRequest) { this.maintenanceRequest = maintenanceRequest; }

    public User getTechnician() { return technician; }
    public void setTechnician(User technician) { this.technician = technician; }

    public User getAssignedBy() { return assignedBy; }
    public void setAssignedBy(User assignedBy) { this.assignedBy = assignedBy; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }

    public String getWorkPerformed() { return workPerformed; }
    public void setWorkPerformed(String workPerformed) { this.workPerformed = workPerformed; }

    public int getProgressPercent() { return progressPercent; }
    public void setProgressPercent(int progressPercent) { this.progressPercent = progressPercent; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public LocalDateTime getScheduledDate() { return scheduledDate; }
    public void setScheduledDate(LocalDateTime scheduledDate) { this.scheduledDate = scheduledDate; }

    public int getEstimatedDurationMinutes() { return estimatedDurationMinutes; }
    public void setEstimatedDurationMinutes(int estimatedDurationMinutes) {
        this.estimatedDurationMinutes = estimatedDurationMinutes;
    }

    public LocalDateTime getPlannedEndDate() { return plannedEndDate; }
    public void setPlannedEndDate(LocalDateTime plannedEndDate) { this.plannedEndDate = plannedEndDate; }

    public LocalDateTime getStartDate() { return startDate; }
    public void setStartDate(LocalDateTime startDate) { this.startDate = startDate; }

    public LocalDateTime getCompletionDate() { return completionDate; }
    public void setCompletionDate(LocalDateTime completionDate) { this.completionDate = completionDate; }

    public RequestStatus getStatus() { return status; }
    public void setStatus(RequestStatus status) { this.status = status; }

    public int getVersion() { return version; }
}