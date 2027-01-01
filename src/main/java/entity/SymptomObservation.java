package entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A symptom that was checked on a request. A missing row means "not checked", never "absent". */
@Entity
@Table(name = "symptom_observations")
public class SymptomObservation extends BaseEntity {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "maintenance_request_id", nullable = false)
    private MaintenanceRequest maintenanceRequest;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "symptom_id", nullable = false)
    private Symptom symptom;

    @Column(name = "present", nullable = false)
    private boolean present;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "observed_by_id", nullable = false)
    private User observedBy;

    public MaintenanceRequest getMaintenanceRequest() { return maintenanceRequest; }
    public void setMaintenanceRequest(MaintenanceRequest maintenanceRequest) { this.maintenanceRequest = maintenanceRequest; }

    public Symptom getSymptom() { return symptom; }
    public void setSymptom(Symptom symptom) { this.symptom = symptom; }

    public boolean isPresent() { return present; }
    public void setPresent(boolean present) { this.present = present; }

    public User getObservedBy() { return observedBy; }
    public void setObservedBy(User observedBy) { this.observedBy = observedBy; }
}
