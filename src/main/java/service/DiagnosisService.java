package service;

import entity.Cause;
import entity.CauseHypothesis;
import entity.EquipmentType;
import entity.Intervention;
import entity.MaintenanceRequest;
import entity.OutcomeDecision;
import entity.RepairAttempt;
import entity.Solution;
import entity.Symptom;
import entity.SymptomObservation;
import entity.User;
import enums.HypothesisStatus;
import enums.ImmediateResult;
import enums.RequestStatus;
import enums.RoleName;
import enums.SolutionStatus;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import knowledge.CaseSimilarity;
import knowledge.CauseRanking;
import knowledge.CauseScore;
import knowledge.PastCase;
import repository.CatalogueRepository;
import repository.DiagnosisRepository;
import repository.MaintenanceRequestRepository;
import repository.RepairAttemptRepository;
import repository.SolutionRepository;
import repository.UserRepository;
import security.AccessPolicy;
import util.AccessDeniedException;
import util.Db;
import util.Lang;
import util.NotFoundException;

/** Records how a problem is being solved, and suggests causes and fixes learned from earlier requests. */
public class DiagnosisService {
    private static final int MAX_CAUSES = 5;
    private static final int MAX_SIMILAR = 5;
    private static final double MIN_SIMILARITY = 0.3;
    private static final double MENTIONED_WEIGHT = 0.1;
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final DiagnosisRepository diagnosis = new DiagnosisRepository();
    private final RepairAttemptRepository attempts = new RepairAttemptRepository();
    private final SolutionRepository solutions = new SolutionRepository();
    private final CatalogueRepository<Symptom> symptoms = new CatalogueRepository<>(Symptom.class);
    private final CatalogueRepository<Cause> causes = new CatalogueRepository<>(Cause.class);
    private final UserRepository users = new UserRepository();
    private final ApplicationSettingsService settings = new ApplicationSettingsService();
    private final SolutionService ratings = new SolutionService();
    private final KnowledgeAccess access = new KnowledgeAccess();

    public static final class SymptomRow {
        private final Symptom symptom;
        private final Boolean present;
        private final boolean usual;

        private SymptomRow(Symptom symptom, Boolean present, boolean usual) {
            this.usual = usual;
            this.symptom = symptom;
            this.present = present;
        }

        public Symptom getSymptom() { return symptom; }
        /** Checked at least once on this type of equipment; the other symptoms are shown separately. */
        public boolean isUsual() { return usual; }
        public String getState() { return present == null ? "unchecked" : present ? "present" : "absent"; }
    }

    public static final class AttemptRow {
        private final RepairAttempt attempt;
        private final OutcomeDecision decision;
        private final String state;

        private AttemptRow(RepairAttempt attempt, OutcomeDecision decision, String state) {
            this.attempt = attempt;
            this.decision = decision;
            this.state = state;
        }

        public RepairAttempt getAttempt() { return attempt; }
        public OutcomeDecision getDecision() { return decision; }
        public String getState() { return state; }
    }

    /** A possible cause with the reasons for its rank and the published fixes for it. */
    public static final class Suggestion {
        private final Cause cause;
        private final CauseScore score;
        private final List<String> reasonsFor;
        private final List<String> reasonsAgainst;
        private final List<SolutionService.Rated> solutions;

        private Suggestion(Cause cause, CauseScore score, List<String> reasonsFor, List<String> reasonsAgainst,
                           List<SolutionService.Rated> solutions) {
            this.cause = cause;
            this.score = score;
            this.reasonsFor = reasonsFor;
            this.reasonsAgainst = reasonsAgainst;
            this.solutions = solutions;
        }

        public Cause getCause() { return cause; }
        public CauseScore getScore() { return score; }
        public List<String> getReasonsFor() { return reasonsFor; }
        public List<String> getReasonsAgainst() { return reasonsAgainst; }
        public List<SolutionService.Rated> getSolutions() { return solutions; }
    }

    public static final class SimilarCase {
        private final MaintenanceRequest request;
        private final double similarity;
        private final boolean sameMachine;
        private final String causes;
        private final List<AttemptRow> attempts;

        private SimilarCase(MaintenanceRequest request, double similarity, boolean sameMachine, String causes,
                            List<AttemptRow> attempts) {
            this.request = request;
            this.similarity = similarity;
            this.sameMachine = sameMachine;
            this.causes = causes;
            this.attempts = attempts;
        }

        public MaintenanceRequest getRequest() { return request; }
        public long getSimilarityPercent() { return Math.round(100 * similarity); }
        public boolean isSameMachine() { return sameMachine; }
        public String getCauses() { return causes; }
        public List<AttemptRow> getAttempts() { return attempts; }
    }

    public static final class View {
        private MaintenanceRequest request;
        private EquipmentType type;
        private boolean canObserve;
        private boolean canRecord;
        private List<SymptomRow> symptoms = List.of();
        private List<CauseHypothesis> hypotheses = List.of();
        private List<AttemptRow> attempts = List.of();
        private List<Suggestion> suggestions = List.of();
        private List<SimilarCase> similarCases = List.of();
        private List<Solution> usableSolutions = List.of();
        private int caseCount;
        private int minimumCases;
        private String nextCheck;
        private Long nextCheckSymptomId;

        public MaintenanceRequest getRequest() { return request; }
        public EquipmentType getType() { return type; }
        public boolean isCanObserve() { return canObserve; }
        public boolean isCanRecord() { return canRecord; }
        public List<SymptomRow> getSymptoms() { return symptoms; }
        public List<CauseHypothesis> getHypotheses() { return hypotheses; }
        public List<AttemptRow> getAttempts() { return attempts; }
        public List<Suggestion> getSuggestions() { return suggestions; }
        public List<SimilarCase> getSimilarCases() { return similarCases; }
        public List<Solution> getUsableSolutions() { return usableSolutions; }
        public int getCaseCount() { return caseCount; }
        public int getMinimumCases() { return minimumCases; }
        public boolean isEnoughCases() { return caseCount >= minimumCases; }
        /** In the evaluation (docs/evaluation), scores learned from fewer than 50 cases were clearly too confident. */
        public boolean isEarlyEstimate() { return caseCount < 50; }
        public String getNextCheck() { return nextCheck; }
        public Long getNextCheckSymptomId() { return nextCheckSymptomId; }
        public boolean isOtherSymptoms() {
            return symptoms.stream().anyMatch(s -> !s.usual);
        }
        public boolean isAnythingObserved() {
            return symptoms.stream().anyMatch(s -> s.present != null);
        }
    }

    public View view(Long requestId, Long userId, RoleName role) {
        KnowledgeAccess.requireMember(role);
        return Db.read(() -> {
            MaintenanceRequest request = existing(requestId);
            EquipmentType type = request.getEquipment().getEquipmentType();
            if (!access.canJudge(userId, role, type == null ? null : type.getId())
                    && access.ownIntervention(request, userId, RequestStatus.values()) == null) {
                throw new AccessDeniedException("You cannot access the diagnosis of this request");
            }
            View view = new View();
            view.request = request;
            view.type = type;
            boolean open = type != null && !request.isPreventive();
            view.canObserve = open && access.ownIntervention(request, userId, RequestStatus.ASSIGNED,
                    RequestStatus.IN_PROGRESS) != null;
            view.canRecord = open && access.ownIntervention(request, userId, RequestStatus.IN_PROGRESS) != null;
            Map<Long, Boolean> observed = observed(requestId);
            Set<Long> usual = type == null ? Set.of() : diagnosis.solvedCases(type.getId(), requestId).stream()
                    .flatMap(c -> c.observations().keySet().stream()).collect(Collectors.toSet());
            view.symptoms = symptoms.findAll().stream()
                    .sorted(Comparator.comparing(Symptom::getPhenomenon, String.CASE_INSENSITIVE_ORDER))
                    .map(s -> new SymptomRow(s, observed.get(s.getId()),
                            usual.isEmpty() || usual.contains(s.getId()) || observed.containsKey(s.getId()))).toList();
            view.hypotheses = diagnosis.hypotheses(requestId);
            view.attempts = attemptRows(requestId);
            if (type != null) {
                suggest(view, observed);
            }
            return view;
        });
    }

    private void suggest(View view, Map<Long, Boolean> observed) {
        Map<Long, Symptom> symptomById = symptoms.findAll().stream()
                .collect(Collectors.toMap(Symptom::getId, s -> s));
        Map<Long, String> phenomena = symptomById.values().stream()
                .collect(Collectors.toMap(Symptom::getId, Symptom::getPhenomenon));
        Map<Long, Cause> causeById = causes.findAll().stream().collect(Collectors.toMap(Cause::getId, c -> c));
        List<PastCase> history = diagnosis.solvedCases(view.type.getId(), view.request.getId());
        Set<Long> ruledOut = view.hypotheses.stream().filter(h -> h.getStatus() == HypothesisStatus.RULED_OUT)
                .map(h -> h.getCause().getId()).collect(Collectors.toSet());
        CauseRanking ranking = new CauseRanking(history, phenomena, ruledOut);
        view.caseCount = ranking.size();
        view.minimumCases = settings.knowledge().minimumCases();
        List<SolutionService.Rated> published = ratings.rate(
                solutions.search(null, view.type.getId(), SolutionStatus.PUBLISHED));
        view.usableSolutions = solutions.search(null, view.type.getId(), null).stream()
                .filter(s -> s.getStatus() != SolutionStatus.RETIRED).toList();

        if (view.isEnoughCases() && !observed.isEmpty()) {
            List<CauseScore> scores = ranking.rank(observed);
            List<Suggestion> suggestions = new ArrayList<>();
            for (CauseScore score : scores.subList(0, Math.min(MAX_CAUSES, scores.size()))) {
                suggestions.add(new Suggestion(causeById.get(score.getCauseId()), score,
                        reasons(score, symptomById, true), reasons(score, symptomById, false),
                        published.stream()
                                .filter(s -> s.getSolution().getCause().getId().equals(score.getCauseId())).toList()));
            }
            view.suggestions = suggestions;
            boolean confirmed = view.hypotheses.stream().anyMatch(h -> h.getStatus() == HypothesisStatus.CONFIRMED);
            if (scores.size() > 1 && !confirmed) {
                Long symptom = ranking.bestNextCheck(observed.keySet(), scores.get(0).getCauseId(),
                        scores.get(1).getCauseId());
                if (symptom != null) {
                    view.nextCheckSymptomId = symptom;
                    view.nextCheck = Lang.t("Check for \"{0}\": it best separates \"{1}\" from \"{2}\".",
                            Lang.t(symptomById.get(symptom).getName()),
                            Lang.t(causeById.get(scores.get(0).getCauseId()).getName()),
                            Lang.t(causeById.get(scores.get(1).getCauseId()).getName()));
                }
            }
        }

        Map<PastCase, Double> similar = new HashMap<>();
        for (PastCase past : history) {
            double similarity = CaseSimilarity.between(observed, past.observations(), phenomena);
            if (similarity >= MIN_SIMILARITY) {
                similar.put(past, similarity);
            }
        }
        Long machine = view.request.getEquipment().getId();
        view.similarCases = similar.entrySet().stream()
                .map(e -> similarCase(e.getKey(), e.getValue(), machine, causeById))
                .sorted(Comparator.comparingDouble((SimilarCase c) -> -c.similarity)
                        .thenComparing(c -> !c.sameMachine)
                        .thenComparing(c -> c.request.getCreatedAt(), Comparator.reverseOrder()))
                .limit(MAX_SIMILAR).toList();
    }

    private SimilarCase similarCase(PastCase past, double similarity, Long machine, Map<Long, Cause> causeById) {
        MaintenanceRequest request = requests.findById(past.requestId());
        return new SimilarCase(request, similarity, request.getEquipment().getId().equals(machine),
                past.causes().stream().map(id -> Lang.t(causeById.get(id).getName())).sorted().collect(Collectors.joining(", ")),
                attemptRows(past.requestId()));
    }

    private static List<String> reasons(CauseScore score, Map<Long, Symptom> symptomById, boolean supporting) {
        return score.getContributions().stream()
                .filter(c -> supporting ? c.weight() > MENTIONED_WEIGHT : c.weight() < -MENTIONED_WEIGHT)
                .map(c -> Lang.t(symptomById.get(c.symptomId()).getName())
                        + " (" + Lang.t(c.present() ? "present" : "absent") + ")").toList();
    }

    /** Must be called inside a unit of work. */
    List<AttemptRow> attemptRows(Long requestId) {
        Set<Long> disputed = attempts.recurrencesOfRequest(requestId).stream()
                .filter(r -> r.getAssessment() == enums.RecurrenceAssessment.PENDING)
                .map(r -> r.getRepairAttempt().getId()).collect(Collectors.toSet());
        return attempts.findByRequest(requestId).stream().map(a -> {
            OutcomeDecision decision = attempts.currentDecision(a.getId());
            return new AttemptRow(a, decision, OutcomeService.stateOf(a, decision, disputed.contains(a.getId())));
        }).toList();
    }

    private Map<Long, Boolean> observed(Long requestId) {
        return diagnosis.observations(requestId).stream()
                .collect(Collectors.toMap(o -> o.getSymptom().getId(), SymptomObservation::isPresent));
    }

    /** Saves the whole symptom form. Symptoms that are not in the map become "not checked". */
    public void saveObservations(Long requestId, Map<Long, Boolean> states, Long userId) {
        Db.tx(() -> {
            MaintenanceRequest request = existing(requestId);
            requireOwnWork(request, userId, RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS);
            Map<Long, SymptomObservation> current = diagnosis.observations(requestId).stream()
                    .collect(Collectors.toMap(o -> o.getSymptom().getId(), o -> o));
            User observer = users.findById(userId);
            current.forEach((symptomId, observation) -> {
                Boolean state = states.get(symptomId);
                if (state == null) {
                    diagnosis.delete(observation);
                } else if (state != observation.isPresent()) {
                    observation.setPresent(state);
                    observation.setObservedBy(observer);
                }
            });
            states.forEach((symptomId, present) -> {
                if (!current.containsKey(symptomId)) {
                    observe(request, symptomId, present, observer);
                }
            });
        });
    }

    /** Answers one question of the assistant and leaves the other symptoms as they are. */
    public void saveObservation(Long requestId, Long symptomId, boolean present, Long userId) {
        Db.tx(() -> {
            MaintenanceRequest request = existing(requestId);
            requireOwnWork(request, userId, RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS);
            User observer = users.findById(userId);
            SymptomObservation current = diagnosis.observations(requestId).stream()
                    .filter(o -> o.getSymptom().getId().equals(symptomId)).findFirst().orElse(null);
            if (current == null) {
                observe(request, symptomId, present, observer);
            } else {
                current.setPresent(present);
                current.setObservedBy(observer);
            }
        });
    }

    /** Symptoms ticked by the person who reports the problem. Must be called inside a unit of work. */
    void reportSymptoms(MaintenanceRequest request, Collection<Long> present, User observer) {
        present.stream().distinct().forEach(id -> observe(request, id, true, observer));
    }

    /** Must be called inside a unit of work. */
    void copyPresentSymptoms(MaintenanceRequest from, MaintenanceRequest to, User observer) {
        reportSymptoms(to, diagnosis.observations(from.getId()).stream().filter(SymptomObservation::isPresent)
                .map(o -> o.getSymptom().getId()).toList(), observer);
    }

    private void observe(MaintenanceRequest request, Long symptomId, boolean present, User observer) {
        Symptom symptom = symptoms.findById(symptomId);
        if (symptom == null) {
            throw new IllegalArgumentException("Select symptoms from the list");
        }
        SymptomObservation observation = new SymptomObservation();
        observation.setMaintenanceRequest(request);
        observation.setSymptom(symptom);
        observation.setPresent(present);
        observation.setObservedBy(observer);
        diagnosis.save(observation);
    }

    /** Adds a suspected cause from the list, or a new one typed by the technician. */
    public void suspect(Long requestId, Long causeId, String newCause, Long userId) {
        Db.tx(() -> {
            MaintenanceRequest request = existing(requestId);
            requireOwnWork(request, userId, RequestStatus.IN_PROGRESS);
            Cause cause = cause(causeId, newCause);
            if (hypothesis(requestId, cause) != null) {
                throw new IllegalArgumentException("\"" + cause.getName() + "\" is already listed for this request");
            }
            suspect(request, cause, users.findById(userId));
        });
    }

    private void suspect(MaintenanceRequest request, Cause cause, User author) {
        CauseHypothesis hypothesis = new CauseHypothesis();
        hypothesis.setMaintenanceRequest(request);
        hypothesis.setCause(cause);
        hypothesis.setSuggestedBy(author);
        diagnosis.save(hypothesis);
    }

    /** Confirms a cause or rules it out. The check that proves it is mandatory; several causes may be confirmed. */
    public void concludeCause(Long hypothesisId, HypothesisStatus status, String check, boolean primary, Long userId) {
        if (status != HypothesisStatus.CONFIRMED && status != HypothesisStatus.RULED_OUT) {
            throw new IllegalArgumentException("Choose confirmed or ruled out");
        }
        String evidence = KnowledgeText.required(check, 500, "The check you performed");
        Db.tx(() -> {
            CauseHypothesis hypothesis = diagnosis.findById(hypothesisId);
            if (hypothesis == null) {
                throw new NotFoundException("This cause is no longer listed");
            }
            MaintenanceRequest request = hypothesis.getMaintenanceRequest();
            requireOwnWork(request, userId, RequestStatus.IN_PROGRESS);
            boolean isPrimary = primary && status == HypothesisStatus.CONFIRMED;
            if (isPrimary) {
                diagnosis.hypotheses(request.getId()).forEach(h -> h.setPrimaryCause(false));
                Db.em().flush();
            }
            hypothesis.setStatus(status);
            hypothesis.setCheckPerformed(evidence);
            hypothesis.setPrimaryCause(isPrimary);
            hypothesis.setDecidedBy(users.findById(userId));
            hypothesis.setDecidedAt(LocalDateTime.now());
        });
    }

    /** Records a fix that was tried: an existing solution, or a new draft described on the spot. */
    public void recordAttempt(Long requestId, Long solutionId, Long causeId, String newTitle, String newSteps,
                              ImmediateResult result, String check, Long userId, RoleName role) {
        if (result == null) {
            throw new IllegalArgumentException("Choose the immediate result of the repair");
        }
        String evidence = KnowledgeText.required(check, 500, "How you checked the result");
        Db.tx(() -> {
            MaintenanceRequest request = existing(requestId);
            Intervention intervention = requireOwnWork(request, userId, RequestStatus.IN_PROGRESS);
            EquipmentType type = request.getEquipment().getEquipmentType();
            Solution solution = solutionId != null ? solutions.findById(solutionId)
                    : ratings.create(type.getId(), causeId, newTitle, newSteps, userId, role);
            if (solution == null || solution.getStatus() == SolutionStatus.RETIRED
                    || !solution.getEquipmentType().getId().equals(type.getId())) {
                throw new IllegalArgumentException("Select a solution for this type of equipment");
            }
            if (attempts.findByIntervention(intervention.getId()).stream()
                    .anyMatch(a -> a.getSolution().getId().equals(solution.getId()))) {
                throw new IllegalArgumentException("This solution is already recorded for this intervention. "
                        + "Remove it first to change its result.");
            }
            User technician = users.findById(userId);
            RepairAttempt attempt = new RepairAttempt();
            attempt.setIntervention(intervention);
            attempt.setSolution(solution);
            attempt.setImmediateResult(result);
            attempt.setCheckPerformed(evidence);
            attempt.setPerformedBy(technician);
            attempts.save(attempt);
            if (hypothesis(requestId, solution.getCause()) == null) {
                suspect(request, solution.getCause(), technician);
            }
        });
    }

    /**
     * Saves the explanation given at the end of a repair: the solution that was used (a new one is added to the
     * knowledge base as a draft) and, when the repair helped, its cause as confirmed by the check.
     */
    void record(MaintenanceRequest request, RepairReport report, Long userId) {
        Db.tx(() -> {
            Solution known = report.solutionId() == null ? null : solutions.findById(report.solutionId());
            Long causeId = known != null ? known.getCause().getId() : cause(null, report.cause()).getId();
            recordAttempt(request.getId(), report.solutionId(), causeId, report.title(), report.steps(), report.result(),
                    report.check(), userId, RoleName.TECHNICIAN);
            if (report.result() == ImmediateResult.FULL || report.result() == ImmediateResult.PARTIAL) {
                concludeCause(hypothesis(request.getId(), causes.findById(causeId)).getId(), HypothesisStatus.CONFIRMED,
                        report.check(), true, userId);
            }
        });
    }

    public void removeAttempt(Long attemptId, Long userId) {
        Db.tx(() -> {
            RepairAttempt attempt = attempts.findById(attemptId);
            if (attempt == null) {
                throw new NotFoundException("Repair attempt not found");
            }
            requireOwnWork(attempt.getIntervention().getMaintenanceRequest(), userId, RequestStatus.IN_PROGRESS);
            attempts.delete(attempt);
        });
    }

    public int repairCount(Long interventionId) {
        return Db.read(() -> attempts.findByIntervention(interventionId).size());
    }

    public boolean canView(MaintenanceRequest request, Long userId, RoleName role) {
        return role != RoleName.EMPLOYEE && !request.isPreventive() && (AccessPolicy.isStaff(role)
                || Db.read(() -> access.ownIntervention(request, userId, RequestStatus.values()) != null
                || access.canJudge(userId, role, access.expertCheckedType(request))));
    }

    private CauseHypothesis hypothesis(Long requestId, Cause cause) {
        return diagnosis.hypotheses(requestId).stream().filter(h -> h.getCause().getId().equals(cause.getId()))
                .findFirst().orElse(null);
    }

    private Cause cause(Long causeId, String newCause) {
        if (causeId != null) {
            Cause cause = causes.findById(causeId);
            if (cause == null) {
                throw new IllegalArgumentException("Select a cause from the list");
            }
            return cause;
        }
        String name = KnowledgeText.required(newCause, 150, "The cause");
        Cause existing = causes.findByName(name);
        if (existing == null) { // chosen by its name in the other language
            existing = causes.findAll().stream().filter(c -> Lang.t(c.getName()).equalsIgnoreCase(name)).findFirst().orElse(null);
        }
        if (existing != null) {
            return existing;
        }
        Cause created = new Cause();
        created.setName(name);
        return causes.save(created);
    }

    private Intervention requireOwnWork(MaintenanceRequest request, Long userId, RequestStatus... states) {
        if (request.isPreventive()) {
            throw new IllegalArgumentException("Preventive work has no fault to diagnose");
        }
        if (request.getEquipment().getEquipmentType() == null) {
            throw new IllegalArgumentException("Ask an administrator to set the type of this equipment first");
        }
        Intervention own = access.ownIntervention(request, userId, states);
        if (own == null) {
            throw new AccessDeniedException("Only the technician working on this request can record its diagnosis");
        }
        return own;
    }

    private MaintenanceRequest existing(Long id) {
        MaintenanceRequest request = requests.findById(id);
        if (request == null) {
            throw new NotFoundException("Request not found");
        }
        return request;
    }
}
