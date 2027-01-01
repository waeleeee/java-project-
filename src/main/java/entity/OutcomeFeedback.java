package entity;

import enums.FeedbackType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** Append-only statement that a repair still holds. Feedback alone is never counted as evidence. */
@Entity
@Table(name = "outcome_feedback")
public class OutcomeFeedback extends BaseEntity {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "repair_attempt_id", nullable = false)
    private RepairAttempt repairAttempt;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private FeedbackType type;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "given_by_id", nullable = false)
    private User givenBy;

    @Column(name = "observed_on", nullable = false)
    private LocalDate observedOn;

    @Column(name = "details", length = 1000)
    private String details;

    public RepairAttempt getRepairAttempt() { return repairAttempt; }
    public void setRepairAttempt(RepairAttempt repairAttempt) { this.repairAttempt = repairAttempt; }

    public FeedbackType getType() { return type; }
    public void setType(FeedbackType type) { this.type = type; }

    public User getGivenBy() { return givenBy; }
    public void setGivenBy(User givenBy) { this.givenBy = givenBy; }

    public LocalDate getObservedOn() { return observedOn; }
    public void setObservedOn(LocalDate observedOn) { this.observedOn = observedOn; }
    public String getObservedOnText() { return observedOn == null ? "—" : observedOn.toString(); }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
}
