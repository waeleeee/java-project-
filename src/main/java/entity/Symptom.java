package entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Something that can be observed. Symptoms of the same phenomenon share one vote in the diagnosis. */
@Entity
@Table(name = "symptoms")
public class Symptom extends BaseEntity {
    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "phenomenon", nullable = false, length = 100)
    private String phenomenon;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhenomenon() { return phenomenon; }
    public void setPhenomenon(String phenomenon) { this.phenomenon = phenomenon; }
}
