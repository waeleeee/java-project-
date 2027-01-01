package entity;

import enums.DecisionBasis;
import enums.Outcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Accepted result of an attempt. Only the current decision (not superseded) counts as evidence. */
@Entity
@Table(name = "outcome_decisions")
public class OutcomeDecision extends BaseEntity {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "repair_attempt_id", nullable = false)
    private RepairAttempt repairAttempt;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false)
    private Outcome outcome;

    @Enumerated(EnumType.STRING)
    @Column(name = "basis", nullable = false)
    private DecisionBasis basis;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "supporting_feedback_id")
    private OutcomeFeedback supportingFeedback;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "supporting_recurrence_id")
    private Recurrence supportingRecurrence;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "decided_by_id", nullable = false)
    private User decidedBy;

    @Column(name = "decided_at", nullable = false)
    private LocalDateTime decidedAt;

    @Column(name = "reason", length = 1000)
    private String reason;

    @Column(name = "superseded_at")
    private LocalDateTime supersededAt;

    public RepairAttempt getRepairAttempt() { return repairAttempt; }
    public void setRepairAttempt(RepairAttempt repairAttempt) { this.repairAttempt = repairAttempt; }

    public Outcome getOutcome() { return outcome; }
    public void setOutcome(Outcome outcome) { this.outcome = outcome; }

    public DecisionBasis getBasis() { return basis; }
    public void setBasis(DecisionBasis basis) { this.basis = basis; }

    public OutcomeFeedback getSupportingFeedback() { return supportingFeedback; }
    public void setSupportingFeedback(OutcomeFeedback supportingFeedback) { this.supportingFeedback = supportingFeedback; }

    public Recurrence getSupportingRecurrence() { return supportingRecurrence; }
    public void setSupportingRecurrence(Recurrence supportingRecurrence) { this.supportingRecurrence = supportingRecurrence; }

    public User getDecidedBy() { return decidedBy; }
    public void setDecidedBy(User decidedBy) { this.decidedBy = decidedBy; }

    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
    public String getDecidedAtText() { return util.Dates.format(decidedAt); }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public LocalDateTime getSupersededAt() { return supersededAt; }
    public void setSupersededAt(LocalDateTime supersededAt) { this.supersededAt = supersededAt; }
    public String getSupersededAtText() { return util.Dates.format(supersededAt); }
}
