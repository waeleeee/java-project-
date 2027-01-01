package service;

import entity.Intervention;
import entity.MaintenanceRequest;
import entity.OutcomeDecision;
import entity.OutcomeFeedback;
import entity.Recurrence;
import entity.RepairAttempt;
import entity.User;
import enums.DecisionBasis;
import enums.FeedbackType;
import enums.ImmediateResult;
import enums.Outcome;
import enums.RecurrenceAssessment;
import enums.RequestStatus;
import enums.RoleName;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import knowledge.OutcomeRules;
import repository.MaintenanceRequestRepository;
import repository.RepairAttemptRepository;
import repository.UserRepository;
import security.AccessPolicy;
import util.AccessDeniedException;
import util.ConflictException;
import util.Db;
import util.NotFoundException;

/**
 * Turns repair results into evidence. Feedback and recurrences are facts; only the current decision of an attempt is
 * counted. Completing an intervention, silence, or missing monitoring data never count as a success.
 */
public class OutcomeService {
    private static final int REMINDER_AFTER_DAYS = 7;
    private final RepairAttemptRepository attempts = new RepairAttemptRepository();
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final UserRepository users = new UserRepository();
    private final NotificationService notifications = new NotificationService();
    private final KnowledgeAccess access = new KnowledgeAccess();

    /** What the requester can do about the repairs of a completed request. */
    public static final class FollowUp {
        private final List<RepairAttempt> awaiting;
        private final boolean pendingReturn;
        private final boolean canConfirm;
        private final boolean canReportReturn;
        private final List<Recurrence> recurrences;

        private FollowUp(List<RepairAttempt> awaiting, boolean pendingReturn, boolean canConfirm,
                         boolean canReportReturn, List<Recurrence> recurrences) {
            this.awaiting = awaiting;
            this.pendingReturn = pendingReturn;
            this.canConfirm = canConfirm;
            this.canReportReturn = canReportReturn;
            this.recurrences = recurrences;
        }

        public boolean isAwaiting() { return !awaiting.isEmpty(); }
        public boolean isPendingReturn() { return pendingReturn; }
        public boolean isCanConfirm() { return canConfirm; }
        public boolean isCanReportReturn() { return canReportReturn; }
        public List<Recurrence> getRecurrences() { return recurrences; }
        public LocalDate getObservationEndsOn() {
            return awaiting.stream().map(RepairAttempt::getObservationEndsOn).max(LocalDate::compareTo).orElse(null);
        }
    }

    /** Work waiting for a manager or an expert. */
    public static final class Queue {
        private final List<Recurrence> disputes;
        private final List<RepairAttempt> unconfirmed;

        private Queue(List<Recurrence> disputes, List<RepairAttempt> unconfirmed) {
            this.disputes = disputes;
            this.unconfirmed = unconfirmed;
        }

        public List<Recurrence> getDisputes() { return disputes; }
        public List<RepairAttempt> getUnconfirmed() { return unconfirmed; }
    }

    /** Called in the transaction that completes the intervention: freezes the attempts and starts the observation. */
    void startObservation(Intervention intervention) {
        for (RepairAttempt attempt : attempts.findByIntervention(intervention.getId())) {
            attempt.setObservationEndsOn(LocalDate.now()
                    .plusDays(attempt.getSolution().getEquipmentType().getObservationDays()));
            Db.em().flush();
            Outcome established = OutcomeRules.establishedByTechnician(attempt.getImmediateResult());
            if (established != null) {
                decide(attempt, established, DecisionBasis.TECHNICIAN_CHECK, attempt.getPerformedBy(),
                        attempt.getCheckPerformed(), null, null);
            }
        }
    }

    public FollowUp followUp(MaintenanceRequest request, Long userId, RoleName role) {
        return Db.read(() -> {
            List<RepairAttempt> all = attempts.findByRequest(request.getId());
            List<RepairAttempt> awaiting = awaiting(all);
            List<Recurrence> recurrences = attempts.recurrencesOfRequest(request.getId());
            boolean pending = pending(recurrences);
            boolean owner = request.getRequester().getId().equals(userId);
            boolean completed = request.getStatus() == RequestStatus.COMPLETED;
            return new FollowUp(awaiting, pending,
                    completed && owner && !pending && !awaiting.isEmpty()
                            && awaiting.stream().allMatch(a -> a.isObservationOver()
                            && !a.getPerformedBy().getId().equals(userId)),
                    completed && !pending && (owner || AccessPolicy.isStaff(role))
                            && all.stream().anyMatch(OutcomeService::mayReturn), recurrences);
        });
    }

    /** Completed requests whose requester can now say whether the repair lasted. */
    public List<MaintenanceRequest> awaitingConfirmation(Long requesterId) {
        return Db.read(() -> {
            Set<Long> disputed = attempts.pendingRecurrences().stream().map(r -> r.getRepairAttempt().getId())
                    .collect(Collectors.toSet());
            return attempts.findUnconfirmed(LocalDate.now()).stream()
                    .filter(a -> !disputed.contains(a.getId()) && !a.getPerformedBy().getId().equals(requesterId))
                    .map(a -> a.getIntervention().getMaintenanceRequest())
                    .filter(r -> r.getRequester().getId().equals(requesterId)).distinct().toList();
        });
    }

    /** Recurrences that were reported as this new request. */
    public List<Recurrence> reportedAs(Long requestId) {
        return Db.read(() -> attempts.recurrencesReportedAs(requestId));
    }

    /** The requester explicitly states that the problem did not come back. */
    public void confirmFixed(Long requestId, String details, Long userId) {
        Db.tx(() -> {
            MaintenanceRequest request = completedRequest(requestId);
            if (!request.getRequester().getId().equals(userId)) {
                throw new AccessDeniedException("Only the person who reported the problem can confirm the repair");
            }
            List<RepairAttempt> awaiting = awaiting(attempts.findByRequest(requestId));
            if (awaiting.isEmpty()) {
                throw new IllegalArgumentException("No repair is waiting for your confirmation");
            }
            for (RepairAttempt attempt : awaiting) {
                support(attempt.getId(), FeedbackType.EMPLOYEE_CONFIRMATION, details, userId);
            }
            notifications.notifyManagers("Repair confirmed by the requester", "\"" + request.getTitle()
                    + "\" is still fixed after its observation period.", "/requests/view?id=" + requestId);
        });
    }

    /** A manager or an expert records a measurement showing that the repair still holds. */
    public void recordCheck(Long attemptId, String measurement, Long userId, RoleName role) {
        String details = KnowledgeText.required(measurement, 1000, "The check and its measured result");
        Db.tx(() -> {
            RepairAttempt attempt = existing(attemptId);
            access.requireJudge(userId, role, attempt.getSolution().getEquipmentType().getId());
            support(attemptId, FeedbackType.OBJECTIVE_CHECK, details, userId);
        });
    }

    private void support(Long attemptId, FeedbackType type, String details, Long userId) {
        RepairAttempt attempt = attempts.lock(attemptId);
        OutcomeRules.requireSupportForFullSuccess(attempt.getPerformedBy().getId(), userId,
                attempt.getObservationEndsOn(), LocalDate.now());
        if (!OutcomeRules.awaitsConfirmation(attempt.getImmediateResult())
                || attempts.currentDecision(attemptId) != null) {
            throw new ConflictException("The result of this repair has already been decided");
        }
        if (pending(attempts.recurrencesOfRequest(attempt.getIntervention().getMaintenanceRequest().getId()))) {
            throw new ConflictException("The problem was reported as returned; a ruling is needed first");
        }
        if (details != null && details.length() > 1000) {
            throw new IllegalArgumentException("Details must be 1000 characters or fewer");
        }
        User author = users.findById(userId);
        OutcomeFeedback feedback = new OutcomeFeedback();
        feedback.setRepairAttempt(attempt);
        feedback.setType(type);
        feedback.setGivenBy(author);
        feedback.setObservedOn(LocalDate.now());
        feedback.setDetails(details == null || details.isBlank() ? null : details.trim());
        attempts.save(feedback);
        decide(attempt, Outcome.FULL_SUCCESS, DecisionBasis.valueOf(type.name()), author, feedback.getDetails(),
                feedback, null);
    }

    /** Opens a new request linked to the earlier repair. Nothing is counted until someone rules on it. */
    public MaintenanceRequest reportReturn(Long requestId, LocalDate occurredOn, String details, Long userId,
                                           RoleName role) {
        String description = KnowledgeText.required(details, 1500, "A description of what came back");
        if (description.length() < 10) {
            throw new IllegalArgumentException("Please describe what came back (at least 10 characters)");
        }
        return Db.tx(() -> {
            MaintenanceRequest request = completedRequest(requestId);
            if (!AccessPolicy.isStaff(role) && !request.getRequester().getId().equals(userId)) {
                throw new AccessDeniedException("Only the requester or a manager can report that the problem returned");
            }
            List<RepairAttempt> concerned = attempts.findByRequest(requestId).stream()
                    .filter(OutcomeService::mayReturn).toList();
            if (concerned.isEmpty()) {
                throw new IllegalArgumentException("No repair was recorded on this request. Create a new request instead.");
            }
            concerned.forEach(a -> attempts.lock(a.getId()));
            if (pending(attempts.recurrencesOfRequest(requestId))) {
                throw new ConflictException("This problem was already reported as returned and is being reviewed");
            }
            LocalDate repairedOn = concerned.stream().map(a -> a.getIntervention().getCompletionDate().toLocalDate())
                    .max(LocalDate::compareTo).orElseThrow();
            if (occurredOn == null || occurredOn.isAfter(LocalDate.now()) || occurredOn.isBefore(repairedOn)) {
                throw new IllegalArgumentException("Enter the date the problem came back, between " + repairedOn
                        + " and today");
            }
            String title = "Returned: " + request.getTitle();
            MaintenanceRequest created = new MaintenanceRequestService().create(userId, request.getEquipment().getId(),
                    title.length() > 200 ? title.substring(0, 200) : title,
                    description + "\n\nReported as a return of request #" + requestId + ".", request.getPriority());
            new DiagnosisService().copyPresentSymptoms(request, created, users.findById(userId));
            for (RepairAttempt attempt : concerned) {
                Recurrence recurrence = new Recurrence();
                recurrence.setRepairAttempt(attempt);
                recurrence.setNewRequest(created);
                recurrence.setOccurredOn(occurredOn);
                recurrence.setReportedBy(users.findById(userId));
                attempts.save(recurrence);
            }
            return created;
        });
    }

    /** Rules on whether a reported return is the repaired fault. The reason must say what was observed. */
    public void rule(Long recurrenceId, RecurrenceAssessment assessment, String reason, Long userId, RoleName role) {
        if (assessment == null || assessment == RecurrenceAssessment.PENDING) {
            throw new IllegalArgumentException("Choose same fault, different fault or cannot tell");
        }
        String observation = KnowledgeText.required(reason, 1000, "What you observed");
        Db.tx(() -> {
            Recurrence recurrence = attempts.lockRecurrence(recurrenceId);
            if (recurrence == null) {
                throw new NotFoundException("This report no longer exists");
            }
            RepairAttempt attempt = attempts.lock(recurrence.getRepairAttempt().getId());
            access.requireJudge(userId, role, attempt.getSolution().getEquipmentType().getId());
            if (attempt.getPerformedBy().getId().equals(userId)) {
                throw new AccessDeniedException("You cannot rule on your own repair");
            }
            if (recurrence.getAssessment() != RecurrenceAssessment.PENDING) {
                throw new ConflictException("Somebody else has already ruled on this report");
            }
            User judge = users.findById(userId);
            recurrence.setAssessment(assessment);
            recurrence.setAssessedBy(judge);
            recurrence.setAssessedAt(LocalDateTime.now());
            recurrence.setReason(observation);
            Db.em().flush();
            OutcomeDecision current = attempts.currentDecision(attempt.getId());
            Outcome outcome = OutcomeRules.afterRuling(assessment, recurrence.isWithinObservation(),
                    attempt.isObservationOver(), attempt.getImmediateResult(),
                    current == null ? null : current.getOutcome());
            if (outcome != null) {
                decide(attempt, outcome, DecisionBasis.RULING, judge, observation, null, recurrence);
            }
            notifications.notifyUser(attempt.getPerformedBy(), "Returned problem reviewed",
                    "\"" + attempt.getIntervention().getMaintenanceRequest().getTitle() + "\": "
                            + assessment.getLabel().toLowerCase() + ". " + observation,
                    "/interventions/view?id=" + attempt.getIntervention().getId());
        });
    }

    public Queue queue(Long userId, RoleName role) {
        KnowledgeAccess.requireMember(role);
        return Db.read(() -> {
            List<Recurrence> pending = attempts.pendingRecurrences();
            Set<Long> disputed = pending.stream().map(r -> r.getRepairAttempt().getId()).collect(Collectors.toSet());
            return new Queue(pending.stream().filter(r -> mayJudge(r.getRepairAttempt(), userId, role)).toList(),
                    attempts.findUnconfirmed(LocalDate.now()).stream()
                            .filter(a -> !disputed.contains(a.getId()) && mayJudge(a, userId, role)).toList());
        });
    }

    private boolean mayJudge(RepairAttempt attempt, Long userId, RoleName role) {
        return !attempt.getPerformedBy().getId().equals(userId)
                && access.canJudge(userId, role, attempt.getSolution().getEquipmentType().getId());
    }

    /** Asks each requester once whether the fix lasted, then reminds them once. Silence stays "unconfirmed". */
    public int sendFollowUps(LocalDateTime now) {
        return Db.tx(() -> {
            Set<Long> disputed = attempts.pendingRecurrences().stream().map(r -> r.getRepairAttempt().getId())
                    .collect(Collectors.toSet());
            Map<MaintenanceRequest, List<RepairAttempt>> byRequest = attempts.findUnconfirmed(now.toLocalDate()).stream()
                    .filter(a -> !disputed.contains(a.getId()) && a.getReminderSentAt() == null)
                    .filter(a -> a.getFollowUpSentAt() == null
                            || !a.getFollowUpSentAt().plusDays(REMINDER_AFTER_DAYS).isAfter(now))
                    .collect(Collectors.groupingBy(a -> a.getIntervention().getMaintenanceRequest(),
                            LinkedHashMap::new, Collectors.toList()));
            byRequest.forEach((request, due) -> {
                boolean first = due.stream().anyMatch(a -> a.getFollowUpSentAt() == null);
                String target = "/requests/view?id=" + request.getId();
                if (due.stream().anyMatch(a -> a.getPerformedBy().getId().equals(request.getRequester().getId()))) {
                    notifications.notifyManagers("Repair needs an independent check", "The technician who repaired \""
                            + request.getTitle() + "\" also reported it. Record a check in Validation.", target);
                } else {
                    notifications.notifyUser(request.getRequester(), first ? "Did the repair last?"
                            : "Reminder: did the repair last?", "Tell us whether \"" + request.getTitle()
                            + "\" is still fixed. Your answer helps future repairs.", target);
                }
                for (RepairAttempt attempt : due) {
                    if (attempt.getFollowUpSentAt() == null) {
                        attempt.setFollowUpSentAt(now);
                    } else {
                        attempt.setReminderSentAt(now);
                    }
                }
            });
            return byRequest.size();
        });
    }

    static String stateOf(RepairAttempt attempt, OutcomeDecision decision, boolean disputed) {
        if (disputed) {
            return "Disputed";
        }
        if (decision != null) {
            return decision.getOutcome().getLabel();
        }
        if (attempt.getObservationEndsOn() == null) {
            return "Work in progress";
        }
        return attempt.isObservationOver() ? "Unconfirmed" : "Under observation until " + attempt.getObservationEndsOn();
    }

    private void decide(RepairAttempt attempt, Outcome outcome, DecisionBasis basis, User author, String reason,
                        OutcomeFeedback feedback, Recurrence recurrence) {
        OutcomeDecision decision = new OutcomeDecision();
        decision.setRepairAttempt(attempt);
        decision.setOutcome(outcome);
        decision.setBasis(basis);
        decision.setDecidedBy(author);
        decision.setDecidedAt(LocalDateTime.now());
        decision.setReason(reason);
        decision.setSupportingFeedback(feedback);
        decision.setSupportingRecurrence(recurrence);
        attempts.decide(decision);
    }

    private List<RepairAttempt> awaiting(List<RepairAttempt> all) {
        return all.stream().filter(a -> a.getObservationEndsOn() != null
                && OutcomeRules.awaitsConfirmation(a.getImmediateResult())
                && attempts.currentDecision(a.getId()) == null).toList();
    }

    private static boolean mayReturn(RepairAttempt attempt) {
        return attempt.getImmediateResult() != ImmediateResult.NONE && attempt.getObservationEndsOn() != null;
    }

    private static boolean pending(List<Recurrence> recurrences) {
        return recurrences.stream().anyMatch(r -> r.getAssessment() == RecurrenceAssessment.PENDING);
    }

    private MaintenanceRequest completedRequest(Long id) {
        MaintenanceRequest request = requests.findById(id);
        if (request == null) {
            throw new NotFoundException("Request not found");
        }
        if (request.getStatus() != RequestStatus.COMPLETED) {
            throw new IllegalArgumentException("This request is not completed yet");
        }
        return request;
    }

    private RepairAttempt existing(Long id) {
        RepairAttempt attempt = attempts.findById(id);
        if (attempt == null) {
            throw new NotFoundException("Repair attempt not found");
        }
        return attempt;
    }
}
