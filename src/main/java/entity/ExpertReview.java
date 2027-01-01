package entity;

import enums.ReviewStance;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Opinion of a qualified expert on a solution. Deliberately has no link to outcomes. */
@Entity
@Table(name = "expert_reviews")
public class ExpertReview extends BaseEntity {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "solution_id", nullable = false)
    private Solution solution;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "reviewer_id", nullable = false)
    private User reviewer;

    @Enumerated(EnumType.STRING)
    @Column(name = "stance", nullable = false)
    private ReviewStance stance;

    @Column(name = "reason", nullable = false, length = 1000)
    private String reason;

    @Column(name = "superseded_at")
    private LocalDateTime supersededAt;

    public Solution getSolution() { return solution; }
    public void setSolution(Solution solution) { this.solution = solution; }

    public User getReviewer() { return reviewer; }
    public void setReviewer(User reviewer) { this.reviewer = reviewer; }

    public ReviewStance getStance() { return stance; }
    public void setStance(ReviewStance stance) { this.stance = stance; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public LocalDateTime getSupersededAt() { return supersededAt; }
    public void setSupersededAt(LocalDateTime supersededAt) { this.supersededAt = supersededAt; }
    public String getSupersededAtText() { return util.Dates.format(supersededAt); }
}
