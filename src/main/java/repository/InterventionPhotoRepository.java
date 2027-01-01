package repository;

import entity.InterventionPhoto;
import enums.PhotoStage;
import java.util.Collection;
import java.util.List;

public class InterventionPhotoRepository extends AbstractRepository<InterventionPhoto> {
    /** Everything about a photo except its bytes. */
    public static final class Info {
        private final Long id;
        private final Long interventionId;
        private final PhotoStage stage;
        private final String caption;

        public Info(Long id, Long interventionId, PhotoStage stage, String caption) {
            this.id = id;
            this.interventionId = interventionId;
            this.stage = stage;
            this.caption = caption;
        }

        public Long getId() { return id; }
        public Long getInterventionId() { return interventionId; }
        public PhotoStage getStage() { return stage; }
        public String getCaption() { return caption; }
    }

    public InterventionPhotoRepository() {
        super(InterventionPhoto.class);
    }

    public List<Info> findInfo(Collection<Long> interventionIds) {
        if (interventionIds.isEmpty()) {
            return List.of();
        }
        return em().createQuery("SELECT new repository.InterventionPhotoRepository$Info(p.id, p.intervention.id, "
                        + "p.stage, p.caption) FROM InterventionPhoto p WHERE p.intervention.id IN :ids ORDER BY p.id",
                        Info.class).setParameter("ids", interventionIds).getResultList();
    }
}
