package entity;

import enums.HypothesisStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;

/** A cause suspected, ruled out or confirmed while solving a request. Several causes may be confirmed. */
@Entity
@Table(name = "cause_hypotheses")
public class CauseHypothesis extends BaseEntity {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "maintenance_request_id", nullable = false)
    private MaintenanceRequest maintenanceRequest;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "cause_id", nullable = false)
    private Cause cause;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private HypothesisStatus status = HypothesisStatus.SUSPECTED;

    @Column(name = "check_performed", length = 500)
    private String checkPerformed;

    @Column(name = "primary_cause", nullable = false)
    private boolean primaryCause;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "suggested_by_id", nullable = false)
    private User suggestedBy;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "decided_by_id")
    private User decidedBy;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    public MaintenanceRequest getMaintenanceRequest() { return maintenanceRequest; }
    public void setMaintenanceRequest(MaintenanceRequest maintenanceRequest) { this.maintenanceRequest = maintenanceRequest; }

    public Cause getCause() { return cause; }
    public void setCause(Cause cause) { this.cause = cause; }

    public HypothesisStatus getStatus() { return status; }
    public void setStatus(HypothesisStatus status) { this.status = status; }

    public String getCheckPerformed() { return checkPerformed; }
    public void setCheckPerformed(String checkPerformed) { this.checkPerformed = checkPerformed; }

    public boolean isPrimaryCause() { return primaryCause; }
    public void setPrimaryCause(boolean primaryCause) { this.primaryCause = primaryCause; }

    public User getSuggestedBy() { return suggestedBy; }
    public void setSuggestedBy(User suggestedBy) { this.suggestedBy = suggestedBy; }

    public User getDecidedBy() { return decidedBy; }
    public void setDecidedBy(User decidedBy) { this.decidedBy = decidedBy; }

    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
    public String getDecidedAtText() { return util.Dates.format(decidedAt); }
}
