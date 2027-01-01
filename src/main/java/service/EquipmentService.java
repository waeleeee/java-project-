package service;

import entity.Equipment;
import entity.EquipmentType;
import entity.MaintenanceHistory;
import enums.EquipmentStatus;
import java.time.LocalDate;
import java.util.List;
import repository.CatalogueRepository;
import repository.EquipmentRepository;
import repository.MaintenanceHistoryRepository;
import repository.UserRepository;
import util.Db;
import util.NotFoundException;

public class EquipmentService {
    private final EquipmentRepository equipment = new EquipmentRepository();
    private final MaintenanceHistoryRepository history = new MaintenanceHistoryRepository();
    private final UserRepository users = new UserRepository();
    private final CatalogueRepository<EquipmentType> types = new CatalogueRepository<>(EquipmentType.class);

    public List<Equipment> search(String q, EquipmentStatus status) {
        return Db.read(() -> equipment.search(q, status));
    }

    public Equipment get(Long id) {
        Equipment e = Db.read(() -> equipment.findById(id));
        if (e == null) {
            throw new NotFoundException("Equipment not found");
        }
        return e;
    }

    public List<MaintenanceHistory> historyOf(Long equipmentId) {
        return Db.read(() -> history.findByEquipment(equipmentId));
    }

    private static void validate(String name, String location, String requiredSpecialty) {
        if (name == null || name.trim().length() < 2 || name.length() > 100) {
            throw new IllegalArgumentException("Equipment name is required (2-100 characters)");
        }
        if (location != null && location.length() > 100) {
            throw new IllegalArgumentException("Location is too long");
        }
        if (requiredSpecialty != null && requiredSpecialty.trim().length() > 100) {
            throw new IllegalArgumentException("Required specialty is too long");
        }
    }

    public Equipment create(String name, String description, String serial, EquipmentStatus status, String location,
                            String requiredSpecialty, Long typeId, LocalDate purchaseDate, Long actingUserId) {
        validate(name, location, requiredSpecialty);
        return Db.tx(() -> {
            String s = (serial == null || serial.isBlank()) ? null : serial.trim();
            if (s != null && equipment.serialExists(s, null)) {
                throw new IllegalArgumentException("Serial number already exists");
            }
            Equipment e = new Equipment(name.trim(), description, s, status == null ? EquipmentStatus.OPERATIONAL : status,
                    location);
            e.setRequiredSpecialty(blankToNull(requiredSpecialty));
            e.setPurchaseDate(purchaseDate);
            e.setEquipmentType(types.findById(typeId));
            equipment.save(e);
            history.save(new MaintenanceHistory(e, "Equipment registered", "Initial status " + e.getStatus(), actingUserId));
            return e;
        });
    }

    public Equipment update(Long id, String name, String description, String serial, EquipmentStatus status,
                            String location, String requiredSpecialty, Long typeId, LocalDate purchaseDate,
                            Long actingUserId) {
        validate(name, location, requiredSpecialty);
        return Db.tx(() -> {
            Equipment e = equipment.findById(id);
            if (e == null) {
                throw new NotFoundException("Equipment not found");
            }
            String s = (serial == null || serial.isBlank()) ? null : serial.trim();
            if (s != null && equipment.serialExists(s, id)) {
                throw new IllegalArgumentException("Serial number already exists");
            }
            EquipmentStatus old = e.getStatus();
            e.setName(name.trim());
            e.setDescription(description);
            e.setSerialNumber(s);
            e.setLocation(location);
            e.setRequiredSpecialty(blankToNull(requiredSpecialty));
            e.setPurchaseDate(purchaseDate);
            e.setEquipmentType(types.findById(typeId));
            if (status != null && status != old) {
                e.setStatus(status);
                history.save(new MaintenanceHistory(e, "Status changed", old + " -> " + status, actingUserId));
            }
            return e;
        });
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Deletes equipment only if no maintenance request references it. */
    public void delete(Long id) {
        Db.tx(() -> {
            Equipment e = equipment.findById(id);
            if (e == null) {
                throw new NotFoundException("Equipment not found");
            }
            if (equipment.countRequests(id) > 0) {
                throw new IllegalArgumentException(
                        "This equipment has maintenance requests. Set it to OUT_OF_SERVICE instead of deleting it.");
            }
            history.deleteByEquipment(id);
            equipment.delete(e);
        });
    }
}
