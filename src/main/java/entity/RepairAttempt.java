package entity;

import enums.ImmediateResult;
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

/** One solution tried during one intervention. Its facts are frozen when the intervention is completed. */
@Entity
@Table(name = "repair_attempts")
public class RepairAttempt extends BaseEntity {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "intervention_id", nullable = false)
    private Intervention intervention;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "solution_id", nullable = false)
    private Solution solution;

    @Enumerated(EnumType.STRING)
    @Column(name = "immediate_result", nullable = false)
    private ImmediateResult immediateResult;

    @Column(name = "check_performed", nullable = false, length = 500)
    private String checkPerformed;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "performed_by_id", nullable = false)
    private User performedBy;

    @Column(name = "observation_ends_on")
    private LocalDate observationEndsOn;

    @Column(name = "follow_up_sent_at")
    private LocalDateTime followUpSentAt;

    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    public Intervention getIntervention() { return intervention; }
    public void setIntervention(Intervention intervention) { this.intervention = intervention; }

    public Solution getSolution() { return solution; }
    public void setSolution(Solution solution) { this.solution = solution; }

    public ImmediateResult getImmediateResult() { return immediateResult; }
    public void setImmediateResult(ImmediateResult immediateResult) { this.immediateResult = immediateResult; }

    public String getCheckPerformed() { return checkPerformed; }
    public void setCheckPerformed(String checkPerformed) { this.checkPerformed = checkPerformed; }

    public User getPerformedBy() { return performedBy; }
    public void setPerformedBy(User performedBy) { this.performedBy = performedBy; }

    public LocalDate getObservationEndsOn() { return observationEndsOn; }
    public void setObservationEndsOn(LocalDate observationEndsOn) { this.observationEndsOn = observationEndsOn; }
    public String getObservationEndsOnText() { return observationEndsOn == null ? "—" : observationEndsOn.toString(); }

    public LocalDateTime getFollowUpSentAt() { return followUpSentAt; }
    public void setFollowUpSentAt(LocalDateTime followUpSentAt) { this.followUpSentAt = followUpSentAt; }
    public String getFollowUpSentAtText() { return util.Dates.format(followUpSentAt); }

    public LocalDateTime getReminderSentAt() { return reminderSentAt; }
    public void setReminderSentAt(LocalDateTime reminderSentAt) { this.reminderSentAt = reminderSentAt; }
    public String getReminderSentAtText() { return util.Dates.format(reminderSentAt); }

    public boolean isObservationOver() {
        return observationEndsOn != null && !LocalDate.now().isBefore(observationEndsOn);
    }
}
