package service;

import entity.Cause;
import entity.EquipmentType;
import entity.ExpertReview;
import entity.OutcomeDecision;
import entity.RepairAttempt;
import entity.Solution;
import enums.Outcome;
import enums.ReviewStance;
import enums.RoleName;
import enums.SolutionStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import knowledge.Reliability;
import repository.CatalogueRepository;
import repository.ExpertRepository;
import repository.RepairAttemptRepository;
import repository.SolutionRepository;
import repository.UserRepository;
import util.AccessDeniedException;
import util.Db;
import util.Lang;
import util.NotFoundException;

/** The library of reusable solutions, their versions, expert opinions and calculated reliability. */
public class SolutionService {
    private static final double DAYS_PER_MONTH = 30.44;
    private final SolutionRepository solutions = new SolutionRepository();
    private final CatalogueRepository<EquipmentType> types = new CatalogueRepository<>(EquipmentType.class);
    private final CatalogueRepository<Cause> causes = new CatalogueRepository<>(Cause.class);
    private final RepairAttemptRepository attempts = new RepairAttemptRepository();
    private final ExpertRepository experts = new ExpertRepository();
    private final UserRepository users = new UserRepository();
    private final ApplicationSettingsService settings = new ApplicationSettingsService();
    private final KnowledgeAccess access = new KnowledgeAccess();

    /** A solution with the evidence behind its estimate. */
    public static final class Rated {
        private final Solution solution;
        private final Reliability reliability;
        private final Map<Outcome, Long> counts;
        private final long machines;
        private final long reviews;

        private Rated(Solution solution, Reliability reliability, Map<Outcome, Long> counts, long machines, long reviews) {
            this.solution = solution;
            this.reliability = reliability;
            this.counts = counts;
            this.machines = machines;
            this.reviews = reviews;
        }

        public Solution getSolution() { return solution; }
        public Reliability getReliability() { return reliability; }
        public long getFull() { return count(Outcome.FULL_SUCCESS); }
        public long getPartial() { return count(Outcome.PARTIAL_SUCCESS); }
        public long getFailed() { return count(Outcome.FAILED); }
        public long getReturned() { return count(Outcome.PROBLEM_RETURNED); }
        public long getInconclusive() { return count(Outcome.INCONCLUSIVE); }
        public long getRepairs() { return getFull() + getPartial() + getFailed() + getReturned(); }
        public long getMachines() { return machines; }
        public long getReviews() { return reviews; }
        private long count(Outcome outcome) { return counts.getOrDefault(outcome, 0L); }
    }

    /** One attempt as shown in the evidence list, without naming the technician: results are not staff scores. */
    public static final class Evidence {
        private final RepairAttempt attempt;
        private final OutcomeDecision decision;
        private final boolean combined;
        private final boolean disputed;

        private Evidence(RepairAttempt attempt, OutcomeDecision decision, boolean combined, boolean disputed) {
            this.attempt = attempt;
            this.decision = decision;
            this.combined = combined;
            this.disputed = disputed;
        }

        public RepairAttempt getAttempt() { return attempt; }
        public OutcomeDecision getDecision() { return decision; }
        public boolean isCombined() { return combined; }
        public String getState() { return OutcomeService.stateOf(attempt, decision, disputed); }
    }

    public static final class Detail {
        private final Rated rated;
        private final List<Evidence> evidence;
        private final List<ExpertReview> reviews;
        private final boolean used;
        private final boolean canJudge;
        private final boolean canEdit;
        private final boolean canReview;

        private Detail(Rated rated, List<Evidence> evidence, List<ExpertReview> reviews, boolean used, boolean canJudge,
                       boolean canEdit, boolean canReview) {
            this.rated = rated;
            this.evidence = evidence;
            this.reviews = reviews;
            this.used = used;
            this.canJudge = canJudge;
            this.canEdit = canEdit;
            this.canReview = canReview;
        }

        public Rated getRated() { return rated; }
        public Solution getSolution() { return rated.getSolution(); }
        public List<Evidence> getEvidence() { return evidence; }
        public List<ExpertReview> getReviews() { return reviews; }
        public boolean isUsed() { return used; }
        public boolean isCanJudge() { return canJudge; }
        public boolean isCanEdit() { return canEdit; }
        public boolean isCanReview() { return canReview; }
        public long getUnconfirmed() {
            return evidence.stream().filter(e -> e.decision == null && !e.disputed && e.attempt.isObservationOver()).count();
        }
    }

    public List<Rated> search(String q, Long equipmentTypeId, SolutionStatus status, RoleName role) {
        KnowledgeAccess.requireMember(role);
        return Db.read(() -> {
            List<Solution> found = solutions.search(q, equipmentTypeId, status);
            if (q == null || q.isBlank() || Lang.current() == Lang.ENGLISH) {
                return rate(found);
            }
            String words = q.strip().toLowerCase(Locale.ROOT);
            return rate(solutions.search(null, equipmentTypeId, status).stream().filter(s -> found.contains(s)
                    || Stream.of(s.getTitle(), s.getSteps(), s.getCause().getName())
                            .anyMatch(text -> Lang.t(text).toLowerCase(Locale.ROOT).contains(words))).toList());
        });
    }

    public Detail detail(Long id, Long userId, RoleName role) {
        KnowledgeAccess.requireMember(role);
        return Db.read(() -> {
            Solution solution = existing(id);
            Map<Long, OutcomeDecision> decisions = attempts.currentDecisions(id).stream()
                    .collect(Collectors.toMap(d -> d.getRepairAttempt().getId(), d -> d));
            java.util.Set<Long> disputed = attempts.pendingRecurrences().stream()
                    .map(r -> r.getRepairAttempt().getId()).collect(Collectors.toSet());
            List<Evidence> evidence = new ArrayList<>();
            for (RepairAttempt attempt : attempts.findBySolution(id)) {
                long applied = attempts.findByIntervention(attempt.getIntervention().getId()).stream()
                        .filter(a -> a.getImmediateResult() != enums.ImmediateResult.NONE).count();
                evidence.add(new Evidence(attempt, decisions.get(attempt.getId()), applied > 1,
                        disputed.contains(attempt.getId())));
            }
            boolean judge = access.canJudge(userId, role, solution.getEquipmentType().getId());
            boolean author = solution.getCreatedBy().getId().equals(userId);
            return new Detail(rate(List.of(solution)).get(0), evidence, experts.currentReviews(id), solutions.isUsed(id),
                    judge, solution.getStatus() != SolutionStatus.RETIRED && (judge || author),
                    access.isExpert(userId, role, solution.getEquipmentType().getId()) && !author
                            && solution.getStatus() != SolutionStatus.RETIRED);
        });
    }

    public Solution create(Long equipmentTypeId, Long causeId, String title, String steps, Long userId, RoleName role) {
        KnowledgeAccess.requireMember(role);
        return Db.tx(() -> {
            Solution solution = new Solution();
            EquipmentType type = types.findById(equipmentTypeId);
            Cause cause = causes.findById(causeId);
            if (type == null || cause == null) {
                throw new IllegalArgumentException("Select an equipment type and a cause");
            }
            solution.setEquipmentType(type);
            solution.setCause(cause);
            solution.setTitle(KnowledgeText.required(title, 200, "Solution title"));
            solution.setSteps(KnowledgeText.required(steps, 10000, "Repair steps"));
            solution.setCreatedBy(users.findById(userId));
            return solutions.save(solution);
        });
    }

    /** Edits an unused solution in place; a used one is frozen, so a new draft version is created instead. */
    public Solution edit(Long id, String title, String steps, Long userId, RoleName role) {
        return Db.tx(() -> {
            Solution solution = existing(id);
            if (!solution.getCreatedBy().getId().equals(userId)) {
                access.requireJudge(userId, role, solution.getEquipmentType().getId());
            }
            if (solution.getStatus() == SolutionStatus.RETIRED) {
                throw new IllegalArgumentException("A retired solution cannot be changed");
            }
            if (!solutions.isUsed(id) && solution.getStatus() == SolutionStatus.DRAFT) {
                solution.setTitle(KnowledgeText.required(title, 200, "Solution title"));
                solution.setSteps(KnowledgeText.required(steps, 10000, "Repair steps"));
                return solution;
            }
            Solution next = create(solution.getEquipmentType().getId(), solution.getCause().getId(), title, steps,
                    userId, role);
            next.setReplaces(solution);
            return next;
        });
    }

    /** Publishing a new version retires the one it replaces; the old evidence stays with the old version. */
    public void publish(Long id, Long userId, RoleName role) {
        Db.tx(() -> {
            Solution solution = existing(id);
            access.requireJudge(userId, role, solution.getEquipmentType().getId());
            if (solution.getStatus() != SolutionStatus.DRAFT) {
                throw new IllegalArgumentException("Only a draft can be published");
            }
            if (solutions.publishedTitleExists(solution)) {
                throw new IllegalArgumentException("A published solution already has this title for the same cause");
            }
            if (solution.getReplaces() != null) {
                solution.getReplaces().setStatus(SolutionStatus.RETIRED);
                Db.em().flush();
            }
            solution.setStatus(SolutionStatus.PUBLISHED);
        });
    }

    public void retire(Long id, Long userId, RoleName role) {
        Db.tx(() -> {
            Solution solution = existing(id);
            access.requireJudge(userId, role, solution.getEquipmentType().getId());
            solution.setStatus(SolutionStatus.RETIRED);
        });
    }

    /** Records an opinion. It replaces the reviewer's previous opinion and never touches the counted results. */
    public void review(Long id, ReviewStance stance, String reason, Long userId, RoleName role) {
        if (stance == null) {
            throw new IllegalArgumentException("Choose supports, neutral or opposes");
        }
        String explanation = KnowledgeText.required(reason, 1000, "The reason for your opinion");
        Db.tx(() -> {
            Solution solution = existing(id);
            if (!access.isExpert(userId, role, solution.getEquipmentType().getId())) {
                throw new AccessDeniedException("Only a designated expert on this type of equipment can give an opinion");
            }
            if (solution.getCreatedBy().getId().equals(userId)) {
                throw new AccessDeniedException("You cannot review a solution you wrote");
            }
            experts.currentReviews(id).stream().filter(r -> r.getReviewer().getId().equals(userId))
                    .forEach(r -> r.setSupersededAt(LocalDateTime.now()));
            Db.em().flush();
            ExpertReview review = new ExpertReview();
            review.setSolution(solution);
            review.setReviewer(users.findById(userId));
            review.setStance(stance);
            review.setReason(explanation);
            experts.saveReview(review);
        });
    }

    /** Best supported first. Must be called inside a unit of work. */
    List<Rated> rate(Collection<Solution> selection) {
        KnowledgeSettings model = settings.knowledge();
        Map<Long, List<OutcomeDecision>> decisions = attempts.currentDecisions(null).stream()
                .collect(Collectors.groupingBy(d -> d.getRepairAttempt().getSolution().getId()));
        Map<Long, List<ExpertReview>> reviews = experts.currentReviews(null).stream()
                .collect(Collectors.groupingBy(r -> r.getSolution().getId()));
        List<Rated> rated = new ArrayList<>();
        for (Solution solution : selection) {
            rated.add(rate(solution, decisions.getOrDefault(solution.getId(), List.of()),
                    reviews.getOrDefault(solution.getId(), List.of()), model, LocalDate.now()));
        }
        rated.sort(Comparator.comparingDouble((Rated r) -> r.getReliability().getFullEstimate()).reversed());
        return rated;
    }

    static Rated rate(Solution solution, List<OutcomeDecision> decisions, List<ExpertReview> reviews,
                      KnowledgeSettings model, LocalDate today) {
        Map<Outcome, Long> counts = new HashMap<>();
        double full = 0;
        double partial = 0;
        double failed = 0;
        for (OutcomeDecision decision : decisions) {
            counts.merge(decision.getOutcome(), 1L, Long::sum);
            double weight = weight(decision.getRepairAttempt().getObservationEndsOn(), model, today);
            switch (decision.getOutcome()) {
                case FULL_SUCCESS -> full += weight;
                case PARTIAL_SUCCESS -> partial += weight;
                case FAILED, PROBLEM_RETURNED -> failed += weight;
                case INCONCLUSIVE -> { }
            }
        }
        long machines = decisions.stream().filter(d -> d.getOutcome() != Outcome.INCONCLUSIVE)
                .map(d -> d.getRepairAttempt().getIntervention().getMaintenanceRequest().getEquipment().getId())
                .distinct().count();
        return new Rated(solution, Reliability.of(full, partial, failed, startingValue(reviews, model)), counts, machines,
                reviews.size());
    }

    /** Average of the experts' opinions; several opinions never add up to more certainty than one. */
    static double startingValue(List<ExpertReview> reviews, KnowledgeSettings model) {
        double support = model.expertSupportPercent() / 100.0;
        return reviews.stream().mapToDouble(r -> switch (r.getStance()) {
            case SUPPORTS -> support;
            case NEUTRAL -> Reliability.NEUTRAL_START;
            case OPPOSES -> 1 - support;
        }).average().orElse(Reliability.NEUTRAL_START);
    }

    /** Old results slowly lose weight: the knowledge becomes less certain, not false. */
    static double weight(LocalDate observedUntil, KnowledgeSettings model, LocalDate today) {
        if (model.halfLifeMonths() == 0 || observedUntil == null || !observedUntil.isBefore(today)) {
            return 1;
        }
        double months = ChronoUnit.DAYS.between(observedUntil, today) / DAYS_PER_MONTH;
        return Math.pow(0.5, months / model.halfLifeMonths());
    }

    private Solution existing(Long id) {
        Solution solution = solutions.findById(id);
        if (solution == null) {
            throw new NotFoundException("Solution not found");
        }
        return solution;
    }
}
