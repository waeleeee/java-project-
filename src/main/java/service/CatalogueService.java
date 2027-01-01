package service;

import entity.Cause;
import entity.EquipmentType;
import entity.ExpertQualification;
import entity.Symptom;
import entity.User;
import enums.RoleName;
import java.util.List;
import repository.CatalogueRepository;
import repository.ExpertRepository;
import repository.UserRepository;
import util.Db;
import util.NotFoundException;

/** Shared vocabulary: equipment types, symptoms, causes, and who is an expert on what. */
public class CatalogueService {
    private final CatalogueRepository<EquipmentType> types = new CatalogueRepository<>(EquipmentType.class);
    private final CatalogueRepository<Symptom> symptoms = new CatalogueRepository<>(Symptom.class);
    private final CatalogueRepository<Cause> causes = new CatalogueRepository<>(Cause.class);
    private final ExpertRepository experts = new ExpertRepository();
    private final UserRepository users = new UserRepository();

    public List<EquipmentType> types() {
        return Db.read(types::findAll);
    }

    /** Sorted by phenomenon so that related symptoms are shown together. */
    public List<Symptom> symptoms() {
        return Db.read(() -> symptoms.findAll().stream().sorted(java.util.Comparator
                .comparing(Symptom::getPhenomenon, String.CASE_INSENSITIVE_ORDER)).toList());
    }

    public List<Cause> causes() {
        return Db.read(causes::findAll);
    }

    public List<ExpertQualification> experts() {
        return Db.read(experts::findAll);
    }

    public List<User> possibleExperts() {
        return Db.read(() -> users.findEnabledByRoles(RoleName.TECHNICIAN));
    }

    /** Creates an equipment type, or updates it when id is given. */
    public void saveType(Long id, String name, int observationDays) {
        String label = KnowledgeText.required(name, 100, "Equipment type name");
        if (observationDays < 1 || observationDays > 365) {
            throw new IllegalArgumentException("The observation period must be between 1 and 365 days");
        }
        Db.tx(() -> {
            EquipmentType type = forUpdate(types, id, label, EquipmentType::getId, EquipmentType::new);
            type.setName(label);
            type.setObservationDays(observationDays);
            types.save(type);
        });
    }

    public void saveSymptom(Long id, String name, String phenomenon) {
        String label = KnowledgeText.required(name, 150, "Symptom");
        String group = KnowledgeText.required(phenomenon, 100, "Phenomenon");
        Db.tx(() -> {
            Symptom symptom = forUpdate(symptoms, id, label, Symptom::getId, Symptom::new);
            symptom.setName(label);
            // Reuse the existing spelling: a typo would silently split one phenomenon into two votes.
            symptom.setPhenomenon(symptoms.findAll().stream().map(Symptom::getPhenomenon)
                    .filter(group::equalsIgnoreCase).findFirst().orElse(group));
            symptoms.save(symptom);
        });
    }

    public void saveCause(Long id, String name, String description) {
        String label = KnowledgeText.required(name, 150, "Cause");
        if (description != null && description.length() > 500) {
            throw new IllegalArgumentException("The description must be 500 characters or fewer");
        }
        Db.tx(() -> {
            Cause cause = forUpdate(causes, id, label, Cause::getId, Cause::new);
            cause.setName(label);
            cause.setDescription(description == null || description.isBlank() ? null : description.trim());
            causes.save(cause);
        });
    }

    public void addExpert(Long userId, Long equipmentTypeId) {
        Db.tx(() -> {
            User user = users.findById(userId);
            EquipmentType type = types.findById(equipmentTypeId);
            if (user == null || !user.isEnabled() || user.getRole() != RoleName.TECHNICIAN || type == null) {
                throw new IllegalArgumentException("Select an enabled technician and an equipment type");
            }
            if (experts.isExpert(userId, equipmentTypeId)) {
                throw new IllegalArgumentException(user.getFullName() + " is already an expert on " + type.getName());
            }
            ExpertQualification qualification = new ExpertQualification();
            qualification.setUser(user);
            qualification.setEquipmentType(type);
            experts.save(qualification);
        });
    }

    /** Past reviews and rulings keep their author; only future ones are prevented. */
    public void removeExpert(Long qualificationId) {
        Db.tx(() -> {
            ExpertQualification qualification = experts.findById(qualificationId);
            if (qualification == null) {
                throw new NotFoundException("Expert qualification not found");
            }
            experts.delete(qualification);
        });
    }

    private static <T> T forUpdate(CatalogueRepository<T> repository, Long id, String name,
                                   java.util.function.Function<T, Long> identifier,
                                   java.util.function.Supplier<T> creator) {
        T sameName = repository.findByName(name);
        if (sameName != null && !identifier.apply(sameName).equals(id)) {
            throw new IllegalArgumentException("\"" + name + "\" already exists");
        }
        T existing = id == null ? creator.get() : repository.findById(id);
        if (existing == null) {
            throw new NotFoundException("This entry no longer exists");
        }
        return existing;
    }
}
