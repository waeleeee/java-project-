package entity;

import enums.RecurrenceAssessment;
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

/** The problem came back after a repair and was reported again as a new request. */
@Entity
@Table(name = "recurrences")
public class Recurrence extends BaseEntity {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "repair_attempt_id", nullable = false)
    private RepairAttempt repairAttempt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "new_request_id", nullable = false)
    private MaintenanceRequest newRequest;

    @Column(name = "occurred_on", nullable = false)
    private LocalDate occurredOn;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "reported_by_id", nullable = false)
    private User reportedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "assessment", nullable = false)
    private RecurrenceAssessment assessment = RecurrenceAssessment.PENDING;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assessed_by_id")
    private User assessedBy;

    @Column(name = "assessed_at")
    private LocalDateTime assessedAt;

    @Column(name = "reason", length = 1000)
    private String reason;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    public RepairAttempt getRepairAttempt() { return repairAttempt; }
    public void setRepairAttempt(RepairAttempt repairAttempt) { this.repairAttempt = repairAttempt; }

    public MaintenanceRequest getNewRequest() { return newRequest; }
    public void setNewRequest(MaintenanceRequest newRequest) { this.newRequest = newRequest; }

    public LocalDate getOccurredOn() { return occurredOn; }
    public void setOccurredOn(LocalDate occurredOn) { this.occurredOn = occurredOn; }
    public String getOccurredOnText() { return occurredOn == null ? "—" : occurredOn.toString(); }

    public User getReportedBy() { return reportedBy; }
    public void setReportedBy(User reportedBy) { this.reportedBy = reportedBy; }

    public RecurrenceAssessment getAssessment() { return assessment; }
    public void setAssessment(RecurrenceAssessment assessment) { this.assessment = assessment; }

    public User getAssessedBy() { return assessedBy; }
    public void setAssessedBy(User assessedBy) { this.assessedBy = assessedBy; }

    public LocalDateTime getAssessedAt() { return assessedAt; }
    public void setAssessedAt(LocalDateTime assessedAt) { this.assessedAt = assessedAt; }
    public String getAssessedAtText() { return util.Dates.format(assessedAt); }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public boolean isWithinObservation() {
        LocalDate end = repairAttempt.getObservationEndsOn();
        return end != null && !occurredOn.isAfter(end);
    }
}
