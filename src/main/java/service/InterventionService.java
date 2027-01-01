package service;

import entity.Equipment;
import entity.Intervention;
import entity.MaintenanceHistory;
import entity.MaintenanceRequest;
import entity.RepairAttempt;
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
import repository.MaintenanceRequestChecklistRepository;
import repository.RepairAttemptRepository;
import repository.TechnicianUnavailabilityRepository;
import repository.UserRepository;
import util.AccessDeniedException;
import util.ConflictException;
import util.Db;
import util.NotFoundException;
import util.RequestWorkflow;

public class InterventionService {
    private final InterventionRepository interventions = new InterventionRepository();
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final MaintenanceRequestChecklistRepository requestChecklist = new MaintenanceRequestChecklistRepository();
    private final MaintenanceHistoryRepository history = new MaintenanceHistoryRepository();
    private final EquipmentRepository equipment = new EquipmentRepository();
    private final UserRepository users = new UserRepository();
    private final TechnicianUnavailabilityRepository unavailability = new TechnicianUnavailabilityRepository();
    private final NotificationService notifications = new NotificationService();
    private final OutcomeService outcomes = new OutcomeService();
    private final RepairAttemptRepository attempts = new RepairAttemptRepository();
    private final DiagnosisService diagnosis = new DiagnosisService();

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

    /** The latest finished work on the same machine: what the next technician wants to know first. */
    public List<Intervention> earlierWork(Intervention current, int limit) {
        return Db.read(() -> interventions.findCompletedForEquipment(
                current.getMaintenanceRequest().getEquipment().getId(), current.getId(), limit));
    }

    public long openWorkload(Long technicianId) {
        return Db.read(() -> interventions.countOpenForTechnician(technicianId));
    }

    /** Managers/admins: assign an APPROVED request to a technician and schedule it. */
    public Intervention assign(Long requestId, Long technicianId, LocalDateTime scheduled, Long managerId) {
        return assign(requestId, technicianId, scheduled, PlanningRules.DEFAULT_DURATION_MINUTES, managerId);
    }

    public Intervention assign(Long requestId, Long technicianId, LocalDateTime scheduled,
                               int durationMinutes, Long managerId) {
        PlanningRules.requireFutureStart(scheduled, LocalDateTime.now());
        LocalDateTime plannedEnd = PlanningRules.plannedEnd(scheduled, durationMinutes);
        return Db.tx(() -> {
            MaintenanceRequest r = requests.findById(requestId);
            if (r == null) {
                throw new NotFoundException("Request not found");
            }
            RequestWorkflow.require(r.getStatus(), RequestStatus.ASSIGNED);
            User tech = users.lockForScheduling(technicianId);
            requireSchedulableTechnician(tech, scheduled, plannedEnd, null);
            User manager = users.findById(managerId);
            Intervention i = new Intervention(r, tech, r.getPriority());
            i.setAssignedBy(manager);
            i.setScheduledDate(scheduled);
            i.setEstimatedDurationMinutes(durationMinutes);
            i.setPlannedEndDate(plannedEnd);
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

    public Intervention plan(Long interventionId, Long technicianId, LocalDateTime scheduled,
                             int durationMinutes, String reason, Long managerId) {
        if (technicianId == null) {
            throw new IllegalArgumentException("Please select a technician");
        }
        PlanningRules.requireReason(reason);
        PlanningRules.requireFutureStart(scheduled, LocalDateTime.now());
        LocalDateTime plannedEnd = PlanningRules.plannedEnd(scheduled, durationMinutes);
        return Db.tx(() -> {
            Intervention i = interventions.findById(interventionId);
            if (i == null) {
                throw new NotFoundException("Intervention not found");
            }
            if (i.getStatus() != RequestStatus.ASSIGNED && i.getStatus() != RequestStatus.IN_PROGRESS) {
                throw new IllegalArgumentException("Only assigned or in-progress interventions can be rescheduled");
            }
            Long oldTechnicianId = i.getTechnician().getId();
            Long firstLock = oldTechnicianId.compareTo(technicianId) <= 0 ? oldTechnicianId : technicianId;
            Long secondLock = oldTechnicianId.compareTo(technicianId) <= 0 ? technicianId : oldTechnicianId;
            User first = users.lockForScheduling(firstLock);
            User second = firstLock.equals(secondLock) ? first : users.lockForScheduling(secondLock);
            User newTechnician = technicianId.equals(firstLock) ? first : second;
            requireSchedulableTechnician(newTechnician, scheduled, plannedEnd, interventionId);
            User manager = users.findById(managerId);
            if (manager == null) {
                throw new AccessDeniedException("Your account is no longer available");
            }

            User oldTechnician = i.getTechnician();
            LocalDateTime oldStart = i.getScheduledDate();
            LocalDateTime oldEnd = i.getPlannedEndDate();
            int oldDuration = i.getEstimatedDurationMinutes();
            String previousWork = i.getWorkPerformed();
            String previousNotes = i.getNotes();
            boolean technicianChanged = !oldTechnicianId.equals(technicianId);

            i.setTechnician(newTechnician);
            i.setScheduledDate(scheduled);
            i.setEstimatedDurationMinutes(durationMinutes);
            i.setPlannedEndDate(plannedEnd);
            i.getMaintenanceRequest().setAssignedTechnicianId(newTechnician.getId());

            String details = scheduleChangeDetails(oldTechnician, newTechnician, oldStart, oldEnd, oldDuration,
                    scheduled, plannedEnd, durationMinutes, reason, manager, previousWork, previousNotes);
            history.save(historyFor(i, technicianChanged ? "Intervention reassigned and rescheduled"
                    : "Intervention rescheduled", details, managerId));

            String target = "/interventions/view?id=" + i.getId();
            if (technicianChanged) {
                notifications.notifyUser(oldTechnician, "Intervention reassigned",
                        "Work on \"" + i.getMaintenanceRequest().getTitle() + "\" was reassigned.");
                notifications.notifyUser(newTechnician, "Intervention assigned to you",
                        "Continue work on \"" + i.getMaintenanceRequest().getTitle() + "\".", target);
            } else {
                notifications.notifyUser(newTechnician, "Intervention rescheduled",
                        "\"" + i.getMaintenanceRequest().getTitle() + "\" has a new schedule.", target);
            }
            notifications.notifyUser(i.getMaintenanceRequest().getRequester(), "Intervention schedule changed",
                    "\"" + i.getMaintenanceRequest().getTitle() + "\" has a new technician or schedule.",
                    "/requests/view?id=" + i.getMaintenanceRequest().getId());
            notifications.notifyManagers("Intervention schedule changed",
                    i.getMaintenanceRequest().getTitle() + " was changed by " + manager.getFullName(), target);
            return i;
        });
    }

    private void requireSchedulableTechnician(User technician, LocalDateTime start, LocalDateTime end,
                                               Long excludedInterventionId) {
        if (technician == null || technician.getRole() != RoleName.TECHNICIAN || !technician.isEnabled()) {
            throw new IllegalArgumentException("Please select an enabled technician");
        }
        if (!technician.isAvailable()) {
            throw new ConflictException(technician.getFullName() + " is marked unavailable for assignments");
        }
        List<entity.TechnicianUnavailability> unavailable = unavailability.findOverlapping(
                technician.getId(), start, end);
        if (!unavailable.isEmpty()) {
            throw new ConflictException(technician.getFullName() + " is unavailable: "
                    + unavailable.get(0).getReason());
        }
        List<Intervention> overlaps = interventions.findOverlappingBookings(
                technician.getId(), start, end, excludedInterventionId);
        if (!overlaps.isEmpty()) {
            Intervention conflict = overlaps.get(0);
            throw new ConflictException(technician.getFullName() + " has an overlapping booking (intervention #"
                    + conflict.getId() + "). Reschedule that work first.");
        }
    }

    static String scheduleChangeDetails(User oldTechnician, User newTechnician,
                                               LocalDateTime oldStart, LocalDateTime oldEnd, int oldDuration,
                                               LocalDateTime newStart, LocalDateTime newEnd, int newDuration,
                                               String reason, User actor, String previousWork, String previousNotes) {
        StringBuilder details = new StringBuilder()
                .append("Changed by ").append(actor.getFullName()).append(". ")
                .append("Technician: ").append(oldTechnician.getFullName()).append(" -> ")
                .append(newTechnician.getFullName()).append(". ")
                .append("Schedule: ").append(util.Dates.format(oldStart)).append(" -> ")
                .append(util.Dates.format(oldEnd)).append(" (").append(oldDuration).append(" min) -> ")
                .append(util.Dates.format(newStart)).append(" – ").append(util.Dates.format(newEnd))
                .append(" (").append(newDuration).append(" min). ")
                .append("Reason: ").append(reason.trim()).append(".");
        if (previousWork != null && !previousWork.isBlank()) {
            details.append(" Previous technician's recorded work: ").append(previousWork.trim());
        }
        if (previousNotes != null && !previousNotes.isBlank()) {
            details.append(" Previous work notes: ").append(previousNotes.trim());
        }
        return details.toString();
    }

    /**
     * Finishes a repair together with its explanation, in one transaction. Nothing is completed when the explanation
     * is missing; repairs already recorded on the diagnosis page count as the explanation.
     */
    public Intervention finish(Long id, RepairReport report, Long technicianId) {
        return Db.tx(() -> {
            Intervention i = interventions.findById(id);
            if (i == null) {
                throw new NotFoundException("Intervention not found");
            }
            if (!i.getTechnician().getId().equals(technicianId)) {
                throw new AccessDeniedException("This intervention is not assigned to you");
            }
            MaintenanceRequest r = i.getMaintenanceRequest();
            if (!feedsKnowledge(r)) {
                return update(id, technicianId, "complete", 0, null,
                        KnowledgeText.required(report.steps(), 1000, "What you did"));
            }
            if (!report.isEmpty()) {
                diagnosis.record(r, report, technicianId);
                notifications.notifyManagers("Repair explained", i.getTechnician().getFullName() + " explained how \""
                        + r.getTitle() + "\" was repaired.", "/interventions/view?id=" + id);
            }
            String summary = attempts.findByIntervention(id).stream().map(InterventionService::summary)
                    .reduce((a, b) -> a + "\n" + b).orElse("");
            return update(id, technicianId, "complete", 0, null,
                    summary.length() > 1000 ? summary.substring(0, 997) + "..." : summary);
        });
    }

    private static String summary(RepairAttempt attempt) {
        return attempt.getSolution().getTitle() + " (" + attempt.getSolution().getCause().getName() + "). "
                + attempt.getImmediateResult().getLabel() + ": " + attempt.getCheckPerformed();
    }

    /** Repairs are learned from when there is a fault to explain and a type of machine to attach it to. */
    private static boolean feedsKnowledge(MaintenanceRequest request) {
        return !request.isPreventive() && request.getEquipment().getEquipmentType() != null;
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
                    if (eq.getStatus() != EquipmentStatus.OUT_OF_SERVICE) {
                        eq.setStatus(EquipmentStatus.UNDER_MAINTENANCE);
                    }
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
                    if (feedsKnowledge(r) && attempts.findByIntervention(id).isEmpty()) {
                        throw new IllegalArgumentException(
                                "Explain how you repaired the machine before finishing: the next technician will need it");
                    }
                    if (i.getWorkPerformed() == null || i.getWorkPerformed().isBlank()) {
                        throw new IllegalArgumentException("Describe the work performed before completing");
                    }
                    if (r.isPreventive()) {
                        long checklistCount = requestChecklist.countForRequest(r.getId());
                        if (checklistCount == 0 || requestChecklist.countIncompleteForRequest(r.getId()) > 0) {
                            throw new IllegalArgumentException(
                                    "Complete every preventive maintenance checklist item before finishing");
                        }
                    }
                    i.setStatus(RequestStatus.COMPLETED);
                    i.setProgressPercent(100);
                    i.setCompletionDate(LocalDateTime.now());
                    r.setStatus(RequestStatus.COMPLETED);
                    eq = equipment.findByIdForUpdate(eq.getId());
                    EquipmentStatus completedStatus = equipmentStatusAfterCompletion(eq.getStatus(),
                            interventions.hasOtherInProgressForEquipment(eq.getId(), i.getId()));
                    eq.setStatus(completedStatus);
                    outcomes.startObservation(i);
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
