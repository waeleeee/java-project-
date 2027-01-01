package entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** The photo of one machine, kept apart from Equipment so that lists never load image bytes. */
@Entity
@Table(name = "equipment_photos")
public class EquipmentPhoto {
    @Id
    @Column(name = "equipment_id")
    private Long equipmentId;

    @Column(name = "image", nullable = false)
    private byte[] image;

    @Column(name = "thumbnail", nullable = false)
    private byte[] thumbnail;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public EquipmentPhoto() {
    }

    public EquipmentPhoto(Long equipmentId, byte[] image, byte[] thumbnail) {
        this.equipmentId = equipmentId;
        this.image = image;
        this.thumbnail = thumbnail;
        this.createdAt = LocalDateTime.now();
    }

    public Long getEquipmentId() { return equipmentId; }
    public byte[] getImage() { return image; }
    public byte[] getThumbnail() { return thumbnail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
