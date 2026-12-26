package entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "preventive_plan_checklist_items",
        uniqueConstraints = @UniqueConstraint(columnNames = {"plan_id", "position"}))
public class PreventivePlanChecklistItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "plan_id", nullable = false)
    private PreventiveMaintenancePlan plan;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "item_text", nullable = false, length = 500)
    private String itemText;

    public PreventiveMaintenancePlan getPlan() { return plan; }
    public void setPlan(PreventiveMaintenancePlan plan) { this.plan = plan; }

    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }

    public String getItemText() { return itemText; }
    public void setItemText(String itemText) { this.itemText = itemText; }
}
