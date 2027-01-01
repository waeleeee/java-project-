package entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Groups similar machines so that a lesson learned on one can help the others. */
@Entity
@Table(name = "equipment_types")
public class EquipmentType extends BaseEntity {
    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "observation_days", nullable = false)
    private int observationDays = 14;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getObservationDays() { return observationDays; }
    public void setObservationDays(int observationDays) { this.observationDays = observationDays; }
}
