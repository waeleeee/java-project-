package service;

import entity.Equipment;
import entity.Intervention;
import entity.MaintenanceHistory;
import entity.MaintenanceRequest;
import entity.User;
import enums.EquipmentStatus;
import enums.RequestStatus;
import enums.RoleName;
import java.time.LocalDateTime;
import java.util.List;
import repository.EquipmentRepository;
import repository.InterventionRepository;
import repository.MaintenanceHistoryRepository;
import repository.MaintenanceRequestRepository;
import repository.UserRepository;
import util.AccessDeniedException;
import util.Db;
import util.NotFoundException;
import util.RequestWorkflow;

public class InterventionService {
    private final InterventionRepository interventions = new InterventionRepository();
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final MaintenanceHistoryRepository history = new MaintenanceHistoryRepository();
    private final EquipmentRepository equipment = new EquipmentRepository();
    private final UserRepository users = new UserRepository();
    private final NotificationService notifications = new NotificationService();

    public List<Intervention> list(Long userId, RoleName role, RequestStatus status) {
        Long tech = role == RoleName.TECHNICIAN ? userId : null;
        return Db.read(() -> interventions.findFiltered(tech, status));
    }

    public Intervention get(Long id, Long userId, RoleName role) {
        Intervention i = Db.read(() -> interventions.findById(id));
        if (i == null) {
            throw new NotFoundException("Intervention not found");
        }
        if (role == RoleName.EMPLOYEE || (role == RoleName.TECHNICIAN && !i.getTechnician().getId().equals(userId))) {
            throw new AccessDeniedException("You cannot access this intervention");
        }
        return i;
    }

    public long openWorkload(Long technicianId) {
        return Db.read(() -> interventions.countOpenForTechnician(technicianId));
    }

    /** Managers/admins: assign an APPROVED request to a technician and schedule it. */
    public Intervention assign(Long requestId, Long technicianId, LocalDateTime scheduled, Long managerId) {
        if (scheduled == null) {
            throw new IllegalArgumentException("Please choose a scheduled date and time");
        }
        return Db.tx(() -> {
            MaintenanceRequest r = requests.findById(requestId);
            if (r == null) {
                throw new NotFoundException("Request not found");
            }
            RequestWorkflow.require(r.getStatus(), RequestStatus.ASSIGNED);
            User tech = users.findById(technicianId);
            if (tech == null || tech.getRole() != RoleName.TECHNICIAN || !tech.isEnabled()) {
                throw new IllegalArgumentException("Please select a valid technician");
            }
            User manager = users.findById(managerId);
            Intervention i = new Intervention(r, tech, r.getPriority());
            i.setAssignedBy(manager);
            i.setScheduledDate(scheduled);
            interventions.save(i);
            r.setStatus(RequestStatus.ASSIGNED);
            r.setAssignedTechnicianId(tech.getId());
            history.save(historyFor(i, "Technician assigned",
                    tech.getFullName() + " for \"" + r.getTitle() + "\"", managerId));
            notifications.notifyUser(tech, "New intervention assigned",
                    r.getTitle() + " on " + r.getEquipment().getName() + " (" + r.getPriority() + ")",
                    "/interventions/view?id=" + i.getId());
            notifications.notifyUser(r.getRequester(), "Technician assigned",
                    "Your request \"" + r.getTitle() + "\" is assigned to " + tech.getFullName() + ".",
                    "/requests/view?id=" + r.getId());
            return i;
        });
    }

    /** Technician actions: start | progress | complete. Only the assigned technician may act. */
    public Intervention update(Long id, Long technicianId, String action, int progress, String notes, String work) {
        return Db.tx(() -> {
            Intervention i = interventions.findById(id);
            if (i == null) {
                throw new NotFoundException("Intervention not found");
            }
            if (!i.getTechnician().getId().equals(technicianId)) {
                throw new AccessDeniedException("This intervention is not assigned to you");
            }
            MaintenanceRequest r = i.getMaintenanceRequest();
            Equipment eq = r.getEquipment();
            if (notes != null && !notes.isBlank()) {
                String line = "[" + util.Dates.format(LocalDateTime.now()) + "] " + notes.trim();
                i.setNotes(i.getNotes() == null ? line : i.getNotes() + "\n" + line);
            }
            if (work != null && !work.isBlank()) {
                i.setWorkPerformed(work.trim());
            }
            switch (action == null ? "" : action) {
                case "start":
                    RequestWorkflow.require(i.getStatus(), RequestStatus.IN_PROGRESS);
                    i.setStatus(RequestStatus.IN_PROGRESS);
                    i.setStartDate(LocalDateTime.now());
                    r.setStatus(RequestStatus.IN_PROGRESS);
                    eq.setStatus(EquipmentStatus.UNDER_MAINTENANCE);
                    history.save(historyFor(i, "Intervention started", r.getTitle(), technicianId));
                    notifications.notifyUser(r.getRequester(), "Work started",
                            "Work has started on \"" + r.getTitle() + "\".", "/requests/view?id=" + r.getId());
                    notifications.notifyManagers("Intervention started",
                            r.getTitle() + " by " + i.getTechnician().getFullName(),
                            "/interventions/view?id=" + i.getId());
                    break;
                case "progress":
                    if (i.getStatus() != RequestStatus.IN_PROGRESS) {
                        throw new IllegalArgumentException("Start the intervention before updating progress");
                    }
                    if (progress < 0 || progress > 99) {
                        throw new IllegalArgumentException("Progress must be between 0 and 99 (use Complete to finish)");
                    }
                    i.setProgressPercent(progress);
                    break;
                case "complete":
                    RequestWorkflow.require(i.getStatus(), RequestStatus.COMPLETED);
                    if (i.getWorkPerformed() == null || i.getWorkPerformed().isBlank()) {
                        throw new IllegalArgumentException("Describe the work performed before completing");
                    }
                    i.setStatus(RequestStatus.COMPLETED);
                    i.setProgressPercent(100);
                    i.setCompletionDate(LocalDateTime.now());
                    r.setStatus(RequestStatus.COMPLETED);
                    eq = equipment.findByIdForUpdate(eq.getId());
                    EquipmentStatus completedStatus = equipmentStatusAfterCompletion(eq.getStatus(),
                            interventions.hasOtherInProgressForEquipment(eq.getId(), i.getId()));
                    eq.setStatus(completedStatus);
                    history.save(historyFor(i, "Intervention completed", i.getWorkPerformed(), technicianId));
                    notifications.notifyUser(r.getRequester(), "Request completed",
                            "\"" + r.getTitle() + "\" has been completed.", "/requests/view?id=" + r.getId());
                    notifications.notifyManagers("Intervention completed",
                            r.getTitle() + " - ready for review", "/interventions/view?id=" + i.getId());
                    break;
                default:
                    throw new IllegalArgumentException("Unknown action");
            }
            return i;
        });
    }

    static EquipmentStatus equipmentStatusAfterCompletion(EquipmentStatus current, boolean anotherInProgress) {
        if (current == EquipmentStatus.OUT_OF_SERVICE) {
            return EquipmentStatus.OUT_OF_SERVICE;
        }
        return anotherInProgress ? EquipmentStatus.UNDER_MAINTENANCE : EquipmentStatus.OPERATIONAL;
    }

    static MaintenanceHistory historyFor(Intervention intervention, String action, String details, Long actorId) {
        MaintenanceHistory record = new MaintenanceHistory(intervention.getMaintenanceRequest().getEquipment(),
                action, details, actorId);
        record.setIntervention(intervention);
        return record;
    }
}
