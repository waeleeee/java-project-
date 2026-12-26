package service;

import entity.Equipment;
import entity.MaintenanceHistory;
import entity.MaintenanceRequest;
import entity.MaintenanceRequestChecklistItem;
import entity.PreventiveMaintenancePlan;
import entity.PreventivePlanChecklistItem;
import entity.User;
import enums.Priority;
import enums.RequestStatus;
import enums.RoleName;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import repository.EquipmentRepository;
import repository.InterventionRepository;
import repository.MaintenanceHistoryRepository;
import repository.MaintenanceRequestChecklistRepository;
import repository.MaintenanceRequestRepository;
import repository.PreventiveMaintenancePlanRepository;
import repository.PreventivePlanChecklistRepository;
import repository.UserRepository;
import util.AccessDeniedException;
import util.Db;
import util.NotFoundException;

public class PreventiveMaintenanceService {
    private static final int DUE_PLAN_BATCH_SIZE = 100;
    private static final int MAX_CHECKLIST_ITEMS = 50;
    private final PreventiveMaintenancePlanRepository plans = new PreventiveMaintenancePlanRepository();
    private final PreventivePlanChecklistRepository planChecklist = new PreventivePlanChecklistRepository();
    private final MaintenanceRequestChecklistRepository requestChecklist = new MaintenanceRequestChecklistRepository();
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final EquipmentRepository equipment = new EquipmentRepository();
    private final UserRepository users = new UserRepository();
    private final InterventionRepository interventions = new InterventionRepository();
    private final MaintenanceHistoryRepository history = new MaintenanceHistoryRepository();
    private final ApplicationSettingsService settings = new ApplicationSettingsService();
    private final NotificationService notifications = new NotificationService();

    public static class PlanData {
        private final PreventiveMaintenancePlan plan;
        private final List<PreventivePlanChecklistItem> checklist;

        public PlanData(PreventiveMaintenancePlan plan, List<PreventivePlanChecklistItem> checklist) {
            this.plan = plan;
            this.checklist = checklist;
        }

        public PreventiveMaintenancePlan getPlan() { return plan; }
        public List<PreventivePlanChecklistItem> getChecklist() { return checklist; }
    }

    public static class PlanSummary {
        private final PreventiveMaintenancePlan plan;
        private final List<PreventivePlanChecklistItem> checklist;

        public PlanSummary(PreventiveMaintenancePlan plan, List<PreventivePlanChecklistItem> checklist) {
            this.plan = plan;
            this.checklist = checklist;
        }

        public PreventiveMaintenancePlan getPlan() { return plan; }
        public List<PreventivePlanChecklistItem> getChecklist() { return checklist; }
    }

    public List<PlanSummary> listPlans() {
        return Db.read(() -> {
            List<PreventiveMaintenancePlan> all = plans.findAllForManagement();
            List<Long> ids = all.stream().map(PreventiveMaintenancePlan::getId).toList();
            Map<Long, List<PreventivePlanChecklistItem>> items = new HashMap<>();
            for (PreventivePlanChecklistItem item : planChecklist.findForPlans(ids)) {
                items.computeIfAbsent(item.getPlan().getId(), ignored -> new ArrayList<>()).add(item);
            }
            return all.stream().map(plan -> new PlanSummary(plan,
                    items.getOrDefault(plan.getId(), List.of()))).toList();
        });
    }

    public PlanData getPlan(Long id) {
        return Db.read(() -> {
            PreventiveMaintenancePlan plan = plans.findById(id);
            if (plan == null) {
                throw new NotFoundException("Preventive maintenance plan not found");
            }
            return new PlanData(plan, planChecklist.findForPlan(id));
        });
    }

    public PreventiveMaintenancePlan savePlan(Long planId, Long equipmentId, Long actorId,
                                                String name, int frequencyDays, int durationMinutes,
                                                LocalDate nextDueDate, boolean active, List<String> checklist) {
        validatePlan(name, frequencyDays, durationMinutes, nextDueDate, checklist);
        return Db.tx(() -> {
            PreventiveMaintenancePlan plan = planId == null ? null : plans.findById(planId);
            if (planId != null && plan == null) {
                throw new NotFoundException("Preventive maintenance plan not found");
            }
            Equipment selectedEquipment = equipment.findById(equipmentId);
            User actor = users.findById(actorId);
            if (selectedEquipment == null || actor == null) {
                throw new IllegalArgumentException("Please select valid equipment");
            }
            if (plan != null && requests.existsPreventiveRequest(plan.getId(), nextDueDate)) {
                throw new IllegalArgumentException("A preventive request already exists for that due date");
            }
            if (plan == null) {
                plan = new PreventiveMaintenancePlan();
                plan.setCreatedBy(actor);
            }
            plan.setName(name.trim());
            plan.setEquipment(selectedEquipment);
            plan.setFrequencyDays(frequencyDays);
            plan.setEstimatedDurationMinutes(durationMinutes);
            plan.setNextDueDate(nextDueDate);
            plan.setActive(active);
            if (planId == null) {
                plans.save(plan);
            }
            planChecklist.deleteForPlan(plan.getId());
            for (int index = 0; index < checklist.size(); index++) {
                PreventivePlanChecklistItem item = new PreventivePlanChecklistItem();
                item.setPlan(plan);
                item.setPosition(index + 1);
                item.setItemText(checklist.get(index).trim());
                planChecklist.save(item);
            }
            return plan;
        });
    }

    public void setPlanActive(Long planId, boolean active) {
        Db.tx(() -> {
            PreventiveMaintenancePlan plan = plans.findById(planId);
            if (plan == null) {
                throw new NotFoundException("Preventive maintenance plan not found");
            }
            plan.setActive(active);
        });
    }

    static void validatePlan(String name, int frequencyDays, int durationMinutes,
                             LocalDate nextDueDate, List<String> checklist) {
        if (name == null || name.trim().length() < 3 || name.trim().length() > 180) {
            throw new IllegalArgumentException("Plan name is required (3-180 characters)");
        }
        if (frequencyDays < 1 || frequencyDays > 3650) {
            throw new IllegalArgumentException("Frequency must be between 1 and 3650 days");
        }
        if (durationMinutes < 1 || durationMinutes > 10080) {
            throw new IllegalArgumentException("Duration must be between 1 and 10080 minutes");
        }
        if (nextDueDate == null) {
            throw new IllegalArgumentException("Next due date is required");
        }
        if (checklist == null || checklist.isEmpty() || checklist.size() > MAX_CHECKLIST_ITEMS) {
            throw new IllegalArgumentException("A plan needs between 1 and 50 checklist items");
        }
        for (String item : checklist) {
            if (item == null || item.isBlank() || item.trim().length() > 500) {
                throw new IllegalArgumentException("Checklist items must be 1-500 characters");
            }
        }
    }

    /** Generates one request per due plan; extra overdue cycles are recorded as skipped history. */
    public int createDueRequests(LocalDate today) {
        if (today == null) {
            throw new IllegalArgumentException("Processing date is required");
        }
        return Db.tx(() -> {
            List<PreventiveMaintenancePlan> duePlans = plans.findDueForUpdate(today, DUE_PLAN_BATCH_SIZE);
            int created = 0;
            for (PreventiveMaintenancePlan plan : duePlans) {
                created += createOneForDuePlan(plan, today);
            }
            return created;
        });
    }

    private int createOneForDuePlan(PreventiveMaintenancePlan plan, LocalDate today) {
        LocalDate requestDueDate = plan.getNextDueDate();
        LocalDate nextDueDate = requestDueDate.plusDays(plan.getFrequencyDays());
        List<LocalDate> skippedDates = new ArrayList<>();
        while (!nextDueDate.isAfter(today)) {
            skippedDates.add(nextDueDate);
            nextDueDate = nextDueDate.plusDays(plan.getFrequencyDays());
        }

        List<PreventivePlanChecklistItem> sourceItems = planChecklist.findForPlan(plan.getId());
        if (sourceItems.isEmpty()) {
            throw new IllegalStateException("Preventive plan " + plan.getId() + " has no checklist items");
        }

        MaintenanceRequest request = new MaintenanceRequest(
                requestTitle(plan.getName(), requestDueDate),
                requestDescription(plan, requestDueDate, skippedDates),
                plan.getEquipment(), plan.getCreatedBy(), Priority.MEDIUM);
        request.setCreatedAt(LocalDateTime.now());
        request.setSlaDueAt(settings.dueAt(request.getCreatedAt(), Priority.MEDIUM));
        request.setPreventivePlan(plan);
        request.setPreventiveDueDate(requestDueDate);
        request.setPreventiveDurationMinutes(plan.getEstimatedDurationMinutes());
        requests.save(request);

        for (int index = 0; index < sourceItems.size(); index++) {
            MaintenanceRequestChecklistItem snapshot = new MaintenanceRequestChecklistItem();
            snapshot.setRequest(request);
            snapshot.setPosition(index + 1);
            snapshot.setItemText(sourceItems.get(index).getItemText());
            requestChecklist.save(snapshot);
        }

        plan.setNextDueDate(nextDueDate);
        history.save(new MaintenanceHistory(plan.getEquipment(), "Preventive request generated",
                generationHistoryDetails(requestDueDate, skippedDates, nextDueDate), plan.getCreatedBy().getId()));
        notifications.notifyManagers("Preventive maintenance request created",
                "Request \"" + request.getTitle() + "\" was created for " + plan.getEquipment().getName() + ".",
                "/requests/view?id=" + request.getId());
        return 1;
    }

    static String generationHistoryDetails(LocalDate requestDueDate, List<LocalDate> skippedDates,
                                          LocalDate nextDueDate) {
        StringBuilder details = new StringBuilder("Created one request for due date ")
                .append(requestDueDate).append('.');
        if (!skippedDates.isEmpty()) {
            details.append(" Skipped due dates: ")
                    .append(skippedDates.stream().map(LocalDate::toString)
                            .collect(java.util.stream.Collectors.joining(", ")))
                    .append('.');
        }
        return details.append(" Next due date: ").append(nextDueDate).append('.').toString();
    }

    private static String requestTitle(String planName, LocalDate dueDate) {
        String title = "Preventive: " + planName + " - due " + dueDate;
        return title.length() <= 200 ? title : title.substring(0, 200);
    }

    private static String requestDescription(PreventiveMaintenancePlan plan, LocalDate dueDate,
                                             List<LocalDate> skippedDates) {
        StringBuilder description = new StringBuilder("Automatically generated preventive maintenance request.\n")
                .append("Plan: ").append(plan.getName()).append("\n")
                .append("Due date: ").append(dueDate).append("\n")
                .append("Estimated duration: ").append(plan.getEstimatedDurationMinutes()).append(" minutes.");
        if (!skippedDates.isEmpty()) {
            description.append("\nSkipped due dates: ")
                    .append(skippedDates.stream().map(LocalDate::toString)
                            .collect(java.util.stream.Collectors.joining(", "))).append('.');
        }
        return description.toString();
    }

    public List<MaintenanceRequestChecklistItem> checklistForIntervention(Long interventionId,
                                                                           Long userId, RoleName role) {
        return Db.read(() -> {
            entity.Intervention intervention = interventions.findById(interventionId);
            if (intervention == null) {
                throw new NotFoundException("Intervention not found");
            }
            requireInterventionAccess(intervention, userId, role);
            return requestChecklist.findForRequest(intervention.getMaintenanceRequest().getId());
        });
    }

    public void setChecklistItem(Long interventionId, Long itemId, boolean completed, Long technicianId) {
        Db.tx(() -> {
            entity.Intervention intervention = interventions.findById(interventionId);
            if (intervention == null) {
                throw new NotFoundException("Intervention not found");
            }
            if (intervention.getStatus() != RequestStatus.IN_PROGRESS) {
                throw new IllegalArgumentException("Start the intervention before completing checklist items");
            }
            if (!intervention.getTechnician().getId().equals(technicianId)) {
                throw new AccessDeniedException("This intervention is not assigned to you");
            }
            MaintenanceRequestChecklistItem item = requestChecklist.findById(itemId);
            if (item == null || !item.getRequest().getId().equals(intervention.getMaintenanceRequest().getId())) {
                throw new NotFoundException("Checklist item not found");
            }
            item.setCompleted(completed);
            item.setCompletedAt(completed ? LocalDateTime.now() : null);
            item.setCompletedBy(completed ? users.findById(technicianId) : null);
        });
    }

    private static void requireInterventionAccess(entity.Intervention intervention, Long userId, RoleName role) {
        if (role == RoleName.TECHNICIAN && !intervention.getTechnician().getId().equals(userId)) {
            throw new AccessDeniedException("This intervention is not assigned to you");
        }
        if (role != RoleName.TECHNICIAN && role != RoleName.MANAGER && role != RoleName.ADMIN) {
            throw new AccessDeniedException("You cannot access this intervention checklist");
        }
    }
}
