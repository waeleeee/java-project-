package service;

import entity.Cause;
import entity.MaintenanceRequest;
import entity.OutcomeDecision;
import entity.Solution;
import entity.Symptom;
import enums.HypothesisStatus;
import enums.Outcome;
import enums.RoleName;
import enums.SolutionStatus;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import knowledge.CaseSimilarity;
import knowledge.PastCase;
import knowledge.ProblemText;
import repository.CatalogueRepository;
import repository.DiagnosisRepository;
import repository.InterventionPhotoRepository;
import repository.InterventionRepository;
import repository.MaintenanceRequestRepository;
import repository.RepairAttemptRepository;
import repository.SolutionRepository;
import util.Db;
import util.Lang;

/**
 * Tells the technician what is probably wrong and what to do, from the repairs this workshop has already done.
 *
 * <p>It works entirely on the local database. When symptoms were checked and enough cases exist, causes are ranked by
 * the evaluated model (CauseRanking). Before that, the words of the problem are compared with past problems, and the
 * causes of the closest ones are proposed as a first idea, clearly presented as weaker.
 */
public class RepairAssistant {
    private static final int MAX_OPTIONS = 3;
    private static final int MAX_MEMORIES = 4;
    private static final int MAX_QUESTIONS = 4;
    private static final double MIN_CLOSENESS = 0.12;
    private static final double SAME_MACHINE_BONUS = 1.15;
    private final DiagnosisService diagnosis = new DiagnosisService();
    private final SolutionService ratings = new SolutionService();
    private final DiagnosisRepository cases = new DiagnosisRepository();
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final RepairAttemptRepository attempts = new RepairAttemptRepository();
    private final InterventionRepository interventions = new InterventionRepository();
    private final InterventionPhotoRepository photos = new InterventionPhotoRepository();
    private final SolutionRepository solutions = new SolutionRepository();
    private final CatalogueRepository<Cause> causes = new CatalogueRepository<>(Cause.class);
    private final CatalogueRepository<Symptom> symptoms = new CatalogueRepository<>(Symptom.class);

    /** One possible cause with the repair to try. */
    public static final class Option {
        private final Cause cause;
        private final String confidence;
        private final List<String> reasons;
        private final SolutionService.Rated fix;
        private final List<String> steps;
        private final String warning;

        private Option(Cause cause, String confidence, List<String> reasons, SolutionService.Rated fix, String warning) {
            this.cause = cause;
            this.confidence = confidence;
            this.reasons = reasons;
            this.fix = fix;
            this.steps = fix == null ? List.of() : stepsOf(fix.getSolution().getSteps());
            this.warning = warning;
        }

        public Cause getCause() { return cause; }
        /** Likely, Possible or Unlikely. */
        public String getConfidence() { return confidence; }
        public List<String> getReasons() { return reasons; }
        public SolutionService.Rated getFix() { return fix; }
        public List<String> getSteps() { return steps; }
        public String getWarning() { return warning; }
    }

    /** A past repair that looks like this one. */
    public static final class Memory {
        private final MaintenanceRequest request;
        private final Long interventionId;
        private final boolean sameMachine;
        private final double closeness;
        private final Set<Long> causeIds;
        private final String causes;
        private final List<DiagnosisService.AttemptRow> attempts;
        private final List<InterventionPhotoRepository.Info> photos;

        private Memory(MaintenanceRequest request, Long interventionId, boolean sameMachine, double closeness,
                       Set<Long> causeIds, String causes, List<DiagnosisService.AttemptRow> attempts,
                       List<InterventionPhotoRepository.Info> photos) {
            this.request = request;
            this.interventionId = interventionId;
            this.sameMachine = sameMachine;
            this.closeness = closeness;
            this.causeIds = causeIds;
            this.causes = causes;
            this.attempts = attempts;
            this.photos = photos;
        }

        public MaintenanceRequest getRequest() { return request; }
        public Long getInterventionId() { return interventionId; }
        public boolean isSameMachine() { return sameMachine; }
        public String getCauses() { return causes; }
        public List<DiagnosisService.AttemptRow> getAttempts() { return attempts; }
        public List<InterventionPhotoRepository.Info> getPhotos() { return photos; }
    }

    /** A symptom worth checking now. */
    public static final class Question {
        private final Symptom symptom;
        private final String why;

        private Question(Symptom symptom, String why) {
            this.symptom = symptom;
            this.why = why;
        }

        public Symptom getSymptom() { return symptom; }
        public String getWhy() { return why; }
    }

    public static final class Advice {
        private DiagnosisService.View view;
        private List<Option> options = List.of();
        private List<Memory> memories = List.of();
        private List<Question> questions = List.of();
        private boolean fromSymptoms;
        private int caseCount;
        private String alert;
        private Cause confirmedCause;
        private Compared compared = new Compared(List.of(), List.of());

        public DiagnosisService.View getView() { return view; }
        public List<Option> getOptions() { return options; }
        public List<Memory> getMemories() { return memories; }
        public List<Question> getQuestions() { return questions; }
        /** False when the advice only comes from the words of the problem. */
        public boolean isFromSymptoms() { return fromSymptoms; }
        public int getCaseCount() { return caseCount; }
        public String getAlert() { return alert; }
        public Cause getConfirmedCause() { return confirmedCause; }
        /** Symptoms already met on this type of machine, the most frequent first. */
        public Set<Long> getUsualSymptomIds() {
            Map<Long, Long> counts = compared.known.stream().flatMap(k -> k.past.observations().entrySet().stream())
                    .filter(Map.Entry::getValue).collect(Collectors.groupingBy(Map.Entry::getKey, Collectors.counting()));
            return counts.entrySet().stream().sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                    .map(Map.Entry::getKey).collect(Collectors.toCollection(java.util.LinkedHashSet::new));
        }
    }

    /** What is known about one solved case while ranking. */
    private record Known(PastCase past, MaintenanceRequest request, boolean sameMachine, double closeness) {
        double rank() {
            return closeness * (sameMachine ? SAME_MACHINE_BONUS : 1);
        }
    }

    /** The past cases and the words that describe them, in the same order. */
    private record Compared(List<Known> known, List<String> texts) {
    }

    /** @param seen what the technician typed for the assistant; may be null */
    public Advice advise(MaintenanceRequest request, String seen, Long userId, RoleName role) {
        return Db.read(() -> {
            Advice advice = new Advice();
            advice.view = diagnosis.view(request.getId(), userId, role);
            if (advice.view.getType() == null) {
                return advice;
            }
            Map<Long, Symptom> symptomById = symptoms.findAll().stream().collect(Collectors.toMap(Symptom::getId, s -> s));
            Map<Long, Cause> causeById = causes.findAll().stream().collect(Collectors.toMap(Cause::getId, c -> c));
            String problem = request.getTitle() + " " + request.getDescription() + " " + (seen == null ? "" : seen);
            advice.compared = compare(advice.view, problem, symptomById, causeById);
            List<Known> known = advice.compared.known;
            advice.caseCount = known.size();
            List<Known> close = known.stream().filter(k -> k.closeness >= MIN_CLOSENESS)
                    .sorted(Comparator.comparingDouble(Known::rank).reversed()
                            .thenComparing(k -> k.request.getCreatedAt(), Comparator.reverseOrder())).toList();
            advice.memories = memories(close, causeById);
            advice.confirmedCause = advice.view.getHypotheses().stream()
                    .filter(h -> h.getStatus() == HypothesisStatus.CONFIRMED).map(h -> h.getCause()).findFirst().orElse(null);
            advice.fromSymptoms = !advice.view.getSuggestions().isEmpty()
                    && advice.view.getSymptoms().stream().anyMatch(s -> !"unchecked".equals(s.getState()));
            advice.options = options(advice, known, close, causeById);
            advice.questions = questions(advice.view, advice.fromSymptoms, problem, close, symptomById);
            advice.alert = alert(advice, known);
            return advice;
        });
    }

    /** The past repair described with the words of this message, or null when none is close. */
    public Memory closest(Advice advice, String message) {
        double[] found = ProblemText.similarities(message, advice.compared.texts);
        int best = -1;
        for (int i = 0; i < found.length; i++) {
            if (found[i] >= 0.2 && (best < 0 || found[i] > found[best])) {
                best = i;
            }
        }
        Map<Long, Cause> causeById = causes.findAll().stream().collect(Collectors.toMap(Cause::getId, c -> c));
        return best < 0 ? null : memories(List.of(advice.compared.known.get(best)), causeById).get(0);
    }

    private Compared compare(DiagnosisService.View view, String problem, Map<Long, Symptom> symptomById,
                                Map<Long, Cause> causeById) {
        List<PastCase> solved = cases.solvedCases(view.getType().getId(), view.getRequest().getId());
        Map<Long, String> phenomena = symptomById.values().stream()
                .collect(Collectors.toMap(Symptom::getId, Symptom::getPhenomenon));
        Map<Long, Boolean> observed = view.getSymptoms().stream().filter(s -> !"unchecked".equals(s.getState()))
                .collect(Collectors.toMap(s -> s.getSymptom().getId(), s -> "present".equals(s.getState())));
        List<MaintenanceRequest> past = solved.stream().map(c -> requests.findById(c.requestId())).toList();
        List<String> texts = new ArrayList<>();
        for (int i = 0; i < solved.size(); i++) {
            texts.add(past.get(i).getTitle() + " " + past.get(i).getDescription() + " "
                    + solved.get(i).observations().entrySet().stream().filter(Map.Entry::getValue)
                            .map(e -> symptomById.get(e.getKey()).getName()).collect(Collectors.joining(" ")) + " "
                    + solved.get(i).causes().stream().map(id -> causeById.get(id).getName())
                            .collect(Collectors.joining(" ")));
        }
        double[] wording = ProblemText.similarities(problem, texts);
        Long machine = view.getRequest().getEquipment().getId();
        List<Known> known = new ArrayList<>();
        for (int i = 0; i < wording.length; i++) {
            double closeness = Math.max(wording[i],
                    CaseSimilarity.between(observed, solved.get(i).observations(), phenomena));
            known.add(new Known(solved.get(i), past.get(i), past.get(i).getEquipment().getId().equals(machine), closeness));
        }
        return new Compared(known, texts);
    }

    private List<Memory> memories(List<Known> close, Map<Long, Cause> causeById) {
        List<Known> selected = close.stream().limit(MAX_MEMORIES).toList();
        Map<Long, Long> workOf = new HashMap<>();
        selected.forEach(k -> interventions.findByRequest(k.request.getId()).stream().findFirst()
                .ifPresent(i -> workOf.put(k.request.getId(), i.getId())));
        Map<Long, List<InterventionPhotoRepository.Info>> pictures = photos.findInfo(workOf.values()).stream()
                .collect(Collectors.groupingBy(InterventionPhotoRepository.Info::getInterventionId));
        return selected.stream().map(k -> new Memory(k.request, workOf.get(k.request.getId()), k.sameMachine, k.closeness,
                k.past.causes(), names(k.past.causes(), causeById), diagnosis.attemptRows(k.request.getId()),
                pictures.getOrDefault(workOf.get(k.request.getId()), List.of()))).toList();
    }

    private List<Option> options(Advice advice, List<Known> known, List<Known> close, Map<Long, Cause> causeById) {
        Long machine = advice.view.getRequest().getEquipment().getId();
        List<OutcomeDecision> failures = attempts.currentDecisions(null).stream()
                .filter(d -> d.getOutcome() == Outcome.FAILED || d.getOutcome() == Outcome.PROBLEM_RETURNED)
                .filter(d -> d.getRepairAttempt().getIntervention().getMaintenanceRequest().getEquipment().getId()
                        .equals(machine))
                .sorted(Comparator.comparing(d -> d.getRepairAttempt().getCreatedAt())).toList();
        List<SolutionService.Rated> published = ratings.rate(
                solutions.search(null, advice.view.getType().getId(), SolutionStatus.PUBLISHED));
        List<Option> options = new ArrayList<>();
        if (advice.fromSymptoms) {
            for (DiagnosisService.Suggestion s : advice.view.getSuggestions()) {
                List<String> reasons = new ArrayList<>();
                if (!s.getReasonsFor().isEmpty()) {
                    reasons.add(Lang.t("Fits what was observed: {0}", String.join(", ", s.getReasonsFor())));
                }
                if (!s.getReasonsAgainst().isEmpty()) {
                    reasons.add(Lang.t("Does not fit: {0}", String.join(", ", s.getReasonsAgainst())));
                }
                options.add(option(s.getCause(), s.getScore().getBand(), reasons, known, published, failures));
            }
            List<Option> useful = options.stream().filter(o -> !"Unlikely".equals(o.confidence)).toList();
            return (useful.isEmpty() ? options : useful).stream().limit(MAX_OPTIONS).toList();
        }
        Set<Long> ruledOut = advice.view.getHypotheses().stream().filter(h -> h.getStatus() == HypothesisStatus.RULED_OUT)
                .map(h -> h.getCause().getId()).collect(Collectors.toSet());
        Map<Long, Double> votes = new LinkedHashMap<>();
        double total = 0;
        for (Known k : close) {
            total += k.rank();
            k.past.causes().stream().filter(c -> !ruledOut.contains(c)).forEach(c -> votes.merge(c, k.rank(), Double::sum));
        }
        double all = total;
        votes.entrySet().stream().sorted(Map.Entry.<Long, Double>comparingByValue().reversed()).limit(MAX_OPTIONS)
                .forEach(vote -> {
                    long same = close.stream().filter(k -> k.past.causes().contains(vote.getKey())).count();
                    String confidence = same >= 3 && vote.getValue() >= 0.5 * all ? "Likely" : "Possible";
                    options.add(option(causeById.get(vote.getKey()), confidence, List.of(Lang.t(
                            close.size() == 1 ? "The cause in {0} of {1} similar problem" : "The cause in {0} of {1} similar problems",
                            same, close.size())), known, published, failures));
                });
        return options;
    }

    private Option option(Cause cause, String confidence, List<String> reasons, List<Known> known,
                          List<SolutionService.Rated> published, List<OutcomeDecision> failures) {
        List<String> all = new ArrayList<>(reasons);
        List<Known> here = known.stream().filter(k -> k.sameMachine && k.past.causes().contains(cause.getId()))
                .sorted(Comparator.comparing(k -> k.request.getCreatedAt(), Comparator.reverseOrder())).toList();
        if (!here.isEmpty()) {
            all.add(Lang.t(here.size() == 1 ? "Already found on this machine once, last on {1}"
                    : "Already found on this machine {0} times, last on {1}", here.size(),
                    here.get(0).request.getCreatedAt().toLocalDate()));
        }
        // A repair that already failed on this very machine is only proposed when nothing else is known.
        Map<Long, String> failedHere = new LinkedHashMap<>();
        for (OutcomeDecision decision : failures) {
            Solution tried = decision.getRepairAttempt().getSolution();
            if (tried.getCause().getId().equals(cause.getId())) {
                failedHere.put(tried.getId(), Lang.t("\"{0}\" did not last on this machine ({1}).", Lang.t(tried.getTitle()),
                        decision.getRepairAttempt().getCreatedAt().toLocalDate()));
            }
        }
        List<SolutionService.Rated> fixes = published.stream()
                .filter(r -> r.getSolution().getCause().getId().equals(cause.getId())).toList();
        SolutionService.Rated fix = fixes.stream().filter(r -> !failedHere.containsKey(r.getSolution().getId()))
                .findFirst().orElse(fixes.isEmpty() ? null : fixes.get(0));
        String warning = failedHere.isEmpty() ? null : String.join(" ", failedHere.values())
                + (fix != null && !failedHere.containsKey(fix.getSolution().getId()) ? " " + Lang.t("Another repair is proposed here.") : "");
        return new Option(cause, confidence, all, fix, warning);
    }

    private List<Question> questions(DiagnosisService.View view, boolean fromSymptoms, String problem, List<Known> close,
                                     Map<Long, Symptom> symptomById) {
        if (!view.isCanObserve()) {
            return List.of();
        }
        Map<Long, String> reasons = new LinkedHashMap<>();
        List<Symptom> unchecked = view.getSymptoms().stream().filter(s -> "unchecked".equals(s.getState()))
                .map(DiagnosisService.SymptomRow::getSymptom).toList();
        unchecked.stream().filter(s -> ProblemText.mentions(problem, s.getName()))
                .forEach(s -> reasons.put(s.getId(), Lang.t("Seems to be described in the report")));
        if (fromSymptoms && view.getNextCheckSymptomId() != null) {
            reasons.putIfAbsent(view.getNextCheckSymptomId(), Lang.t("Best separates the two first causes"));
        }
        Set<Long> open = unchecked.stream().map(Symptom::getId).collect(Collectors.toSet());
        Map<Long, Double> frequent = new HashMap<>();
        close.forEach(k -> k.past.observations().forEach((symptom, present) -> {
            if (present && open.contains(symptom)) {
                frequent.merge(symptom, k.rank(), Double::sum);
            }
        }));
        frequent.entrySet().stream().sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .forEach(e -> reasons.putIfAbsent(e.getKey(), Lang.t("Seen in similar repairs")));
        return reasons.entrySet().stream().limit(MAX_QUESTIONS)
                .map(e -> new Question(symptomById.get(e.getKey()), e.getValue())).toList();
    }

    private static String alert(Advice advice, List<Known> known) {
        Cause first = advice.confirmedCause != null ? advice.confirmedCause
                : advice.options.isEmpty() ? null : advice.options.get(0).cause;
        if (first == null) {
            return null;
        }
        LocalDateTime year = LocalDateTime.now().minusYears(1);
        long times = known.stream().filter(k -> k.sameMachine && k.past.causes().contains(first.getId())
                && k.request.getCreatedAt().isAfter(year)).count();
        return times < 2 ? null : Lang.t("This machine already had this fault {0} times in 12 months. Look for what makes it "
                + "come back, not only for the broken part.", times);
    }

    private static String names(Set<Long> ids, Map<Long, Cause> causeById) {
        return ids.stream().map(id -> Lang.t(causeById.get(id).getName())).sorted().collect(Collectors.joining(", "));
    }

    /** One entry per line, without the numbering typed by the author. */
    static List<String> stepsOf(String steps) {
        return steps == null ? List.of() : steps.lines().map(line -> line.strip().replaceFirst("^\\d+\\s*[.)-]\\s*", ""))
                .filter(line -> !line.isBlank()).toList();
    }
}
