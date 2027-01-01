package entity;

import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import enums.EquipmentStatus;

@Entity
@Table(name = "equipment")
public class Equipment extends BaseEntity {

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "serial_number", length = 50)
    private String serialNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private EquipmentStatus status;

    @Column(name = "location", length = 100)
    private String location;

    @Column(name = "required_specialty", length = 100)
    private String requiredSpecialty;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "equipment_type_id")
    private EquipmentType equipmentType;

    @Column(name = "purchase_date")
    private java.time.LocalDate purchaseDate;

    @Column(name = "assigned_to_user_id")
    private Long assignedToUserId;

    /** When the photo was last changed; null when the machine has no photo. */
    @Column(name = "photo_updated_at")
    private java.time.LocalDateTime photoUpdatedAt;

    public Equipment() {
    }

    public Equipment(String name, String description, String serialNumber, EquipmentStatus status, String location) {
        this.name = name;
        this.description = description;
        this.serialNumber = serialNumber;
        this.status = status;
        this.location = location;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getSerialNumber() { return serialNumber; }
    public void setSerialNumber(String serialNumber) { this.serialNumber = serialNumber; }

    public EquipmentStatus getStatus() { return status; }
    public void setStatus(EquipmentStatus status) { this.status = status; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getRequiredSpecialty() { return requiredSpecialty; }
    public void setRequiredSpecialty(String requiredSpecialty) { this.requiredSpecialty = requiredSpecialty; }

    public EquipmentType getEquipmentType() { return equipmentType; }
    public void setEquipmentType(EquipmentType equipmentType) { this.equipmentType = equipmentType; }

    public java.time.LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(java.time.LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }

    public Long getAssignedToUserId() { return assignedToUserId; }
    public void setAssignedToUserId(Long assignedToUserId) { this.assignedToUserId = assignedToUserId; }

    public java.time.LocalDateTime getPhotoUpdatedAt() { return photoUpdatedAt; }
    public void setPhotoUpdatedAt(java.time.LocalDateTime photoUpdatedAt) { this.photoUpdatedAt = photoUpdatedAt; }

    public boolean isPhotographed() { return photoUpdatedAt != null; }

    /** Address of the photo, or of the illustration for this type of machine, inside the application. */
    public String getPicturePath() {
        if (photoUpdatedAt == null) {
            return "/assets/img/machines/" + util.MachinePicture.illustration(
                    equipmentType == null ? null : equipmentType.getName(), name) + ".jpg";
        }
        return "/equipment/photo?id=" + getId() + "&v=" + java.sql.Timestamp.valueOf(photoUpdatedAt).getTime();
    }

    public String getThumbnailPath() {
        return photoUpdatedAt == null ? getPicturePath() : getPicturePath() + "&size=small";
    }
}