package entity;

import enums.SolutionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Reusable repair steps for one cause on one type of equipment. Frozen once it has been used. */
@Entity
@Table(name = "solutions")
public class Solution extends BaseEntity {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "equipment_type_id", nullable = false)
    private EquipmentType equipmentType;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "cause_id", nullable = false)
    private Cause cause;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "steps", nullable = false, columnDefinition = "TEXT")
    private String steps;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private SolutionStatus status = SolutionStatus.DRAFT;

    /** Lazy: only the identifier of the previous version is used outside a unit of work. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replaces_id")
    private Solution replaces;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "created_by_id", nullable = false)
    private User createdBy;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    public EquipmentType getEquipmentType() { return equipmentType; }
    public void setEquipmentType(EquipmentType equipmentType) { this.equipmentType = equipmentType; }

    public Cause getCause() { return cause; }
    public void setCause(Cause cause) { this.cause = cause; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getSteps() { return steps; }
    public void setSteps(String steps) { this.steps = steps; }

    public SolutionStatus getStatus() { return status; }
    public void setStatus(SolutionStatus status) { this.status = status; }

    public Solution getReplaces() { return replaces; }
    public void setReplaces(Solution replaces) { this.replaces = replaces; }

    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
}
