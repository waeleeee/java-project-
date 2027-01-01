package service;

import entity.CauseHypothesis;
import entity.OutcomeDecision;
import entity.Recurrence;
import entity.RepairAttempt;
import entity.Solution;
import enums.HypothesisStatus;
import enums.ImmediateResult;
import enums.Outcome;
import enums.RecurrenceAssessment;
import enums.SolutionStatus;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import repository.DiagnosisRepository;
import repository.RepairAttemptRepository;
import repository.SolutionRepository;
import util.Db;

/** What the knowledge base reveals beyond single solutions: recurring faults, conflicts and fragile know-how. */
public class InsightService {
    private static final int RECURRENCE_DAYS = 90;
    private static final int MINIMUM_REPAIRS = 3;
    private final RepairAttemptRepository attempts = new RepairAttemptRepository();
    private final SolutionRepository solutions = new SolutionRepository();
    private final DiagnosisRepository diagnosis = new DiagnosisRepository();
    private final SolutionService ratings = new SolutionService();

    public static final class Fault {
        private final String cause;
        private final String equipmentType;
        private int repairs;
        private int returned;

        private Fault(String cause, String equipmentType) {
            this.cause = cause;
            this.equipmentType = equipmentType;
        }

        public String getCause() { return cause; }
        public String getEquipmentType() { return equipmentType; }
        public int getRepairs() { return repairs; }
        public int getReturned() { return returned; }
        public long getPercent() { return Math.round(100.0 * returned / repairs); }
    }

    public static final class Insights {
        private long validated;
        private long unconfirmed;
        private long disputed;
        private long published;
        private List<Fault> recurringFaults;
        private List<SolutionService.Rated> conflicts;
        private List<SolutionService.Rated> singleHolder;
        private List<Fault> uncovered;

        public long getValidated() { return validated; }
        public long getUnconfirmed() { return unconfirmed; }
        public long getDisputed() { return disputed; }
        public long getPublished() { return published; }
        public List<Fault> getRecurringFaults() { return recurringFaults; }
        public List<SolutionService.Rated> getConflicts() { return conflicts; }
        public List<SolutionService.Rated> getSingleHolder() { return singleHolder; }
        public List<Fault> getUncovered() { return uncovered; }
    }

    public Insights current(LocalDate today) {
        return Db.read(() -> {
            Insights result = new Insights();
            List<OutcomeDecision> decisions = attempts.currentDecisions(null);
            Set<Long> disputed = attempts.pendingRecurrences().stream().map(r -> r.getRepairAttempt().getId())
                    .collect(Collectors.toSet());
            List<Solution> active = solutions.search(null, null, null).stream()
                    .filter(s -> s.getStatus() != SolutionStatus.RETIRED).toList();
            result.validated = decisions.stream().filter(d -> d.getOutcome() != Outcome.INCONCLUSIVE
                    && !disputed.contains(d.getRepairAttempt().getId())).count();
            result.disputed = disputed.size();
            result.unconfirmed = attempts.findUnconfirmed(today).stream().filter(a -> !disputed.contains(a.getId())).count();
            result.published = active.stream().filter(s -> s.getStatus() == SolutionStatus.PUBLISHED).count();

            List<SolutionService.Rated> rated = ratings.rate(active);
            Map<Long, Set<Long>> technicians = decisions.stream().filter(d -> d.getOutcome() != Outcome.INCONCLUSIVE)
                    .collect(Collectors.groupingBy(d -> d.getRepairAttempt().getSolution().getId(),
                            Collectors.mapping(d -> d.getRepairAttempt().getPerformedBy().getId(), Collectors.toSet())));
            result.conflicts = rated.stream().filter(r -> r.getReliability().isConflicting()).toList();
            result.singleHolder = rated.stream().filter(r -> r.getRepairs() >= MINIMUM_REPAIRS
                    && technicians.get(r.getSolution().getId()).size() == 1).toList();
            result.recurringFaults = recurringFaults(attempts.findAll(), attempts.allRecurrences(), today);
            result.uncovered = uncovered(active);
            return result;
        });
    }

    /** Only repairs old enough to have had the whole window to fail are compared, otherwise rates look too low. */
    static List<Fault> recurringFaults(List<RepairAttempt> all, List<Recurrence> recurrences, LocalDate today) {
        Set<Long> returned = new HashSet<>();
        for (Recurrence recurrence : recurrences) {
            if (recurrence.getAssessment() == RecurrenceAssessment.SAME_FAULT && !recurrence.getOccurredOn()
                    .isAfter(completedOn(recurrence.getRepairAttempt()).plusDays(RECURRENCE_DAYS))) {
                returned.add(recurrence.getRepairAttempt().getId());
            }
        }
        Map<String, Fault> faults = new HashMap<>();
        for (RepairAttempt attempt : all) {
            if (attempt.getObservationEndsOn() == null || attempt.getImmediateResult() == ImmediateResult.NONE
                    || completedOn(attempt).plusDays(RECURRENCE_DAYS).isAfter(today)) {
                continue;
            }
            Solution solution = attempt.getSolution();
            Fault fault = faults.computeIfAbsent(solution.getCause().getId() + "/" + solution.getEquipmentType().getId(),
                    ignored -> new Fault(solution.getCause().getName(), solution.getEquipmentType().getName()));
            fault.repairs++;
            fault.returned += returned.contains(attempt.getId()) ? 1 : 0;
        }
        List<Fault> sorted = new ArrayList<>(faults.values());
        sorted.sort(Comparator.comparingDouble((Fault f) -> -(double) f.returned / f.repairs)
                .thenComparing(f -> -f.repairs).thenComparing(Fault::getCause));
        return sorted;
    }

    private static LocalDate completedOn(RepairAttempt attempt) {
        return attempt.getIntervention().getCompletionDate().toLocalDate();
    }

    private List<Fault> uncovered(List<Solution> active) {
        Set<String> covered = active.stream().filter(s -> s.getStatus() == SolutionStatus.PUBLISHED)
                .map(s -> s.getCause().getId() + "/" + s.getEquipmentType().getId()).collect(Collectors.toSet());
        Map<String, Fault> missing = new HashMap<>();
        for (CauseHypothesis hypothesis : diagnosis.findAll()) {
            var type = hypothesis.getMaintenanceRequest().getEquipment().getEquipmentType();
            if (hypothesis.getStatus() != HypothesisStatus.CONFIRMED || type == null) {
                continue;
            }
            String key = hypothesis.getCause().getId() + "/" + type.getId();
            if (!covered.contains(key)) {
                missing.computeIfAbsent(key, ignored -> new Fault(hypothesis.getCause().getName(), type.getName())).repairs++;
            }
        }
        return missing.values().stream().sorted(Comparator.comparing((Fault f) -> -f.repairs)
                .thenComparing(Fault::getCause)).toList();
    }
}
