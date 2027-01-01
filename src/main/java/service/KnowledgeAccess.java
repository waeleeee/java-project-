package service;

import entity.Intervention;
import entity.MaintenanceRequest;
import enums.RequestStatus;
import enums.RoleName;
import repository.ExpertRepository;
import repository.InterventionRepository;
import security.AccessPolicy;
import util.AccessDeniedException;

/** Who may do what in the knowledge module. Must be called inside a unit of work. */
class KnowledgeAccess {
    private final ExpertRepository experts = new ExpertRepository();
    private final InterventionRepository interventions = new InterventionRepository();

    static void requireMember(RoleName role) {
        if (role == RoleName.EMPLOYEE) {
            throw new AccessDeniedException("The knowledge base is reserved for the maintenance team");
        }
    }

    /** Managers and administrators for every type; designated experts for their own types. */
    boolean canJudge(Long userId, RoleName role, Long equipmentTypeId) {
        return AccessPolicy.isStaff(role)
                || (role == RoleName.TECHNICIAN && equipmentTypeId != null && experts.isExpert(userId, equipmentTypeId));
    }

    /** Opinions are reserved for designated experts: managing maintenance does not make someone an expert. */
    boolean isExpert(Long userId, RoleName role, Long equipmentTypeId) {
        return role == RoleName.TECHNICIAN && experts.isExpert(userId, equipmentTypeId);
    }

    void requireJudge(Long userId, RoleName role, Long equipmentTypeId) {
        if (!canJudge(userId, role, equipmentTypeId)) {
            throw new AccessDeniedException("Only a manager or an expert on this type of equipment can do this");
        }
    }

    /** The technician's intervention on this request in one of the given states, or null. */
    Intervention ownIntervention(MaintenanceRequest request, Long userId, RequestStatus... states) {
        return interventions.findByRequest(request.getId()).stream()
                .filter(i -> i.getTechnician().getId().equals(userId) && java.util.List.of(states).contains(i.getStatus()))
                .findFirst().orElse(null);
    }

    Long expertCheckedType(MaintenanceRequest request) {
        return request.getEquipment().getEquipmentType() == null ? null
                : request.getEquipment().getEquipmentType().getId();
    }
}
