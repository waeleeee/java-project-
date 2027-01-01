package service;

import entity.Equipment;
import entity.Intervention;
import entity.MaintenanceRequest;
import entity.User;
import enums.Priority;
import enums.RequestStatus;
import enums.RoleName;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import repository.EquipmentRepository;
import repository.InterventionRepository;
import repository.MaintenanceRequestRepository;
import repository.UserRepository;
import security.AccessPolicy;
import util.AccessDeniedException;
import util.Db;
import util.NotFoundException;
import util.RequestWorkflow;

public class MaintenanceRequestService {
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final EquipmentRepository equipment = new EquipmentRepository();
    private final UserRepository users = new UserRepository();
    private final InterventionRepository interventions = new InterventionRepository();
    private final NotificationService notifications = new NotificationService();
    private final ApplicationSettingsService applicationSettings = new ApplicationSettingsService();

    public MaintenanceRequest create(Long requesterId, Long equipmentId, String title, String description, Priority priority) {
        return create(requesterId, equipmentId, title, description, priority, List.of());
    }

    /** @param symptomIds symptoms the requester noticed; they start the diagnosis */
    public MaintenanceRequest create(Long requesterId, Long equipmentId, String title, String description,
                                     Priority priority, List<Long> symptomIds) {
        if (title == null || title.trim().length() < 3 || title.length() > 200) {
            throw new IllegalArgumentException("Title is required (3-200 characters)");
        }
        if (description == null || description.trim().length() < 10) {
            throw new IllegalArgumentException("Please describe the problem (at least 10 characters)");
        }
        if (priority == null) {
            priority = Priority.MEDIUM;
        }
        final Priority p = priority;
        return Db.tx(() -> {
            User requester = users.findById(requesterId);
            Equipment eq = equipment.findById(equipmentId);
            if (requester == null || eq == null) {
                throw new IllegalArgumentException("Please select a valid equipment");
            }
            MaintenanceRequest r = new MaintenanceRequest(title.trim(), description.trim(), eq, requester, p);
            r.setCreatedAt(LocalDateTime.now().truncatedTo(ChronoUnit.MICROS));
            r.setSlaDueAt(applicationSettings.dueAt(r.getCreatedAt(), p));
            r = requests.save(r);
            new DiagnosisService().reportSymptoms(r, symptomIds, requester);
            notifications.notifyManagers("New maintenance request",
                    requester.getFullName() + " reported: " + r.getTitle() + " (" + eq.getName() + ", " + p + ")",
                    "/requests/view?id=" + r.getId());
            return r;
        });
    }

    /** Role-scoped list: employees see their own, technicians their assigned and own, staff everything. */
    public List<MaintenanceRequest> list(Long userId, RoleName role, RequestStatus status, Priority priority, String q) {
        Long requester = role == RoleName.EMPLOYEE ? userId : null;
        Long technician = role == RoleName.TECHNICIAN ? userId : null;
        return Db.read(() -> requests.search(requester, technician, status, priority, q));
    }

    private static void checkVisible(MaintenanceRequest r, Long userId, RoleName role) {
        boolean ok = AccessPolicy.isStaff(role)
                || r.getRequester().getId().equals(userId)
                || (role == RoleName.TECHNICIAN && userId.equals(r.getAssignedTechnicianId()));
        if (!ok) {
            throw new AccessDeniedException("You cannot access this request");
        }
    }

    public MaintenanceRequest get(Long id, Long userId, RoleName role) {
        MaintenanceRequest r = Db.read(() -> requests.findById(id));
        if (r == null) {
            throw new NotFoundException("Request not found");
        }
        checkVisible(r, userId, role);
        return r;
    }

    public List<Intervention> interventionsOf(Long requestId) {
        return Db.read(() -> interventions.findByRequest(requestId));
    }

    /** decision: approve | reject | hold. Managers/admins only (enforced by the controller too). */
    public MaintenanceRequest review(Long id, String decision, Priority priority, String reason, Long reviewerId) {
        String explanation = reason == null || reason.isBlank() ? null : reason.trim();
        if (!"approve".equals(decision) && explanation == null) {
            throw new IllegalArgumentException("Explain the decision so the requester knows what happens next");
        }
        if (explanation != null && explanation.length() > 500) {
            throw new IllegalArgumentException("The reason must be 500 characters or fewer");
        }
        return Db.tx(() -> {
            MaintenanceRequest r = requests.findById(id);
            if (r == null) {
                throw new NotFoundException("Request not found");
            }
            RequestStatus target;
            switch (decision == null ? "" : decision) {
                case "approve": target = RequestStatus.APPROVED; break;
                case "reject": target = RequestStatus.REJECTED; break;
                case "hold": target = RequestStatus.PENDING; break;
                default: throw new IllegalArgumentException("Unknown decision");
            }
            RequestWorkflow.require(r.getStatus(), target);
            if (priority != null) {
                if (priority != r.getPriority()) {
                    r.setSlaDueAt(applicationSettings.dueAt(r.getCreatedAt(), priority));
                    r.setSlaAlertedAt(null);
                }
                r.setPriority(priority);
            }
            r.setStatus(target);
            r.setReviewReason(explanation);
            notifications.notifyUser(r.getRequester(), "Request " + target,
                    "Your request \"" + r.getTitle() + "\" is now " + target + "."
                            + (explanation == null ? "" : " Reason: " + explanation),
                    "/requests/view?id=" + r.getId());
            return r;
        });
    }

    public MaintenanceRequest cancel(Long id, Long userId, RoleName role) {
        return Db.tx(() -> {
            MaintenanceRequest r = requests.findById(id);
            if (r == null) {
                throw new NotFoundException("Request not found");
            }
            boolean owner = r.getRequester().getId().equals(userId);
            if (!(AccessPolicy.isStaff(role) || (owner && (r.getStatus() == RequestStatus.NEW
                    || r.getStatus() == RequestStatus.PENDING)))) {
                throw new AccessDeniedException("You cannot cancel this request");
            }
            RequestWorkflow.require(r.getStatus(), RequestStatus.CANCELLED);
            for (Intervention i : interventions.findByRequest(id)) {
                if (!RequestWorkflow.isFinal(i.getStatus())) {
                    i.setStatus(RequestStatus.CANCELLED);
                    notifications.notifyUser(i.getTechnician(), "Intervention cancelled",
                            "Request \"" + r.getTitle() + "\" was cancelled.",
                            "/interventions/view?id=" + i.getId());
                }
            }
            r.setStatus(RequestStatus.CANCELLED);
            if (!owner) {
                notifications.notifyUser(r.getRequester(), "Request CANCELLED",
                        "Your request \"" + r.getTitle() + "\" was cancelled by the maintenance team.",
                        "/requests/view?id=" + r.getId());
            } else {
                notifications.notifyManagers("Request cancelled", "Requester cancelled: " + r.getTitle(),
                        "/requests/view?id=" + r.getId());
            }
            return r;
        });
    }
}
