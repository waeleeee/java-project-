package entity;

import enums.PhotoStage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A photo taken while working. Lists use InterventionPhotoRepository.Info, which leaves the image bytes out. */
@Entity
@Table(name = "intervention_photos")
public class InterventionPhoto extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "intervention_id", nullable = false)
    private Intervention intervention;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage", nullable = false)
    private PhotoStage stage;

    @Column(name = "caption", length = 200)
    private String caption;

    @Column(name = "image", nullable = false)
    private byte[] image;

    @Column(name = "thumbnail", nullable = false)
    private byte[] thumbnail;

    public InterventionPhoto() {
    }

    public InterventionPhoto(Intervention intervention, PhotoStage stage, String caption, byte[] image, byte[] thumbnail) {
        this.intervention = intervention;
        this.stage = stage;
        this.caption = caption;
        this.image = image;
        this.thumbnail = thumbnail;
    }

    public Intervention getIntervention() { return intervention; }
    public PhotoStage getStage() { return stage; }
    public String getCaption() { return caption; }
    public byte[] getImage() { return image; }
    public byte[] getThumbnail() { return thumbnail; }
}
