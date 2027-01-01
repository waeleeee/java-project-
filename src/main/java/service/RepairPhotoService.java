package service;

import entity.Intervention;
import entity.InterventionPhoto;
import enums.PhotoStage;
import enums.RequestStatus;
import java.util.List;
import repository.InterventionPhotoRepository;
import repository.InterventionRepository;
import util.AccessDeniedException;
import util.Db;
import util.NotFoundException;
import util.PhotoFile;

/** Photos taken by the technician while repairing. */
public class RepairPhotoService {
    public static final int MAX_PER_INTERVENTION = 12;
    private final InterventionPhotoRepository photos = new InterventionPhotoRepository();
    private final InterventionRepository interventions = new InterventionRepository();

    public List<InterventionPhotoRepository.Info> of(Long interventionId) {
        return Db.read(() -> photos.findInfo(List.of(interventionId)));
    }

    /** Returns the picture as JPEG bytes. */
    public byte[] image(Long id, boolean small) {
        return Db.read(() -> {
            InterventionPhoto photo = photos.findById(id);
            if (photo == null) {
                throw new NotFoundException("Photo not found");
            }
            return small ? photo.getThumbnail() : photo.getImage();
        });
    }

    public void add(Long interventionId, PhotoStage stage, String caption, List<PhotoFile> files, Long userId) {
        if (files.isEmpty()) {
            throw new IllegalArgumentException("Choose at least one photo");
        }
        if (stage == null) {
            throw new IllegalArgumentException("Choose when the photo was taken");
        }
        String text = caption == null || caption.isBlank() ? null : caption.trim();
        if (text != null && text.length() > 200) {
            throw new IllegalArgumentException("The caption must be 200 characters or fewer");
        }
        Db.tx(() -> {
            Intervention intervention = interventions.findById(interventionId);
            if (intervention == null) {
                throw new NotFoundException("Intervention not found");
            }
            requireOpenOwnWork(intervention, userId);
            if (photos.findInfo(List.of(interventionId)).size() + files.size() > MAX_PER_INTERVENTION) {
                throw new IllegalArgumentException("An intervention can have at most " + MAX_PER_INTERVENTION + " photos");
            }
            for (PhotoFile file : files) {
                photos.save(new InterventionPhoto(intervention, stage, text, file.image(), file.thumbnail()));
            }
        });
    }

    /** Returns the intervention the photo belonged to. */
    public Long remove(Long id, Long userId) {
        return Db.tx(() -> {
            InterventionPhoto photo = photos.findById(id);
            if (photo == null) {
                throw new NotFoundException("Photo not found");
            }
            requireOpenOwnWork(photo.getIntervention(), userId);
            photos.delete(photo);
            return photo.getIntervention().getId();
        });
    }

    private static void requireOpenOwnWork(Intervention intervention, Long userId) {
        if (!intervention.getTechnician().getId().equals(userId)) {
            throw new AccessDeniedException("This intervention is not assigned to you");
        }
        if (intervention.getStatus() != RequestStatus.ASSIGNED && intervention.getStatus() != RequestStatus.IN_PROGRESS) {
            throw new IllegalArgumentException("Photos can only be changed while the work is open");
        }
    }
}
