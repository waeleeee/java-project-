package evaluation;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import knowledge.CaseSimilarity;
import knowledge.CauseRanking;
import knowledge.CauseScore;
import knowledge.PastCase;
import knowledge.Reliability;
import org.apache.commons.math3.distribution.BetaDistribution;
import org.apache.commons.math3.random.Well19937c;

/**
 * Experiment on SIMULATED data, run with the production classes: java -cp ... evaluation.KnowledgeEvaluation [folder]
 *
 * <p>The simulated world deliberately breaks the assumptions of the model: symptoms of one phenomenon depend on each
 * other, observations contain errors, many symptoms are not checked, some requests have two causes, and some confirmed
 * causes are wrong. Each world has its own random probabilities. The learning-size threshold is chosen on tuning worlds
 * and every published figure comes from different test worlds.
 */
public final class KnowledgeEvaluation {
    private static final int CAUSES = 6;
    private static final int PHENOMENA = 7;
    private static final int SYMPTOMS = 12;
    private static final int TEST_CASES = 200;
    private static final int WORLDS = 200;
    private static final int[] SIZES = {3, 5, 10, 20, 30, 50, 100, 200};
    private static final double TWO_CAUSES = 0.10;
    private static final double WRONG_OBSERVATION = 0.05;
    private static final double NOT_CHECKED = 0.35;
    private static final double WRONG_CONFIRMATION = 0.08;
    private static final Map<Long, String> GROUPS = IntStream.range(0, SYMPTOMS).boxed()
            .collect(Collectors.toMap(Integer::longValue, s -> "phenomenon-" + s % PHENOMENA));
    private static final Map<Long, String> UNGROUPED = Map.of();

    private KnowledgeEvaluation() {
    }

    /** One simulated plant with its own cause frequencies and symptom probabilities. */
    private static final class World {
        private final Random random;
        private final double[] frequency = new double[CAUSES];
        private final double[][] phenomenon = new double[CAUSES][PHENOMENA];

        private World(long seed) {
            random = new Random(seed);
            for (int c = 0; c < CAUSES; c++) {
                frequency[c] = -Math.log(1 - random.nextDouble());
                for (int p = 0; p < PHENOMENA; p++) {
                    phenomenon[c][p] = random.nextDouble() < 0.35 ? 0.55 + 0.4 * random.nextDouble()
                            : 0.02 + 0.18 * random.nextDouble();
                }
            }
        }

        private long cause() {
            double draw = random.nextDouble() * IntStream.range(0, CAUSES).mapToDouble(c -> frequency[c]).sum();
            for (int c = 0; c < CAUSES; c++) {
                draw -= frequency[c];
                if (draw <= 0) {
                    return c;
                }
            }
            return CAUSES - 1;
        }

        private PastCase next(long id, boolean learning) {
            Set<Long> causes = new HashSet<>(Set.of(cause()));
            if (random.nextDouble() < TWO_CAUSES) {
                causes.add(cause());
            }
            boolean[] happens = new boolean[PHENOMENA];
            for (int p = 0; p < PHENOMENA; p++) {
                for (Long c : causes) {
                    happens[p] |= random.nextDouble() < phenomenon[c.intValue()][p];
                }
            }
            Map<Long, Boolean> seen = new HashMap<>();
            for (long s = 0; s < SYMPTOMS; s++) {
                boolean present = random.nextDouble() < (happens[(int) s % PHENOMENA] ? 0.9 : 0.03);
                if (random.nextDouble() >= NOT_CHECKED) {
                    seen.put(s, present != random.nextDouble() < WRONG_OBSERVATION);
                }
            }
            Set<Long> recorded = learning && random.nextDouble() < WRONG_CONFIRMATION ? Set.of(cause()) : causes;
            return new PastCase(id, seen, recorded);
        }
    }

    /** Sums for one method at one learning size. */
    private static final class Score {
        private int cases;
        private int first;
        private int firstThree;
        private double brier;
        private final double[] binSum = new double[10];
        private final int[] binHits = new int[10];
        private final int[] binCount = new int[10];

        private void add(Map<Long, Double> scores, Set<Long> truth, boolean probabilities) {
            List<Long> order = scores.entrySet().stream().sorted(Map.Entry.<Long, Double>comparingByValue().reversed()
                    .thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey).toList();
            cases++;
            first += !order.isEmpty() && truth.contains(order.get(0)) ? 1 : 0;
            firstThree += order.stream().limit(3).anyMatch(truth::contains) ? 1 : 0;
            if (probabilities) {
                for (long c = 0; c < CAUSES; c++) {
                    double probability = scores.getOrDefault(c, 0.0);
                    int actual = truth.contains(c) ? 1 : 0;
                    brier += Math.pow(probability - actual, 2) / CAUSES;
                    int bin = Math.min(9, (int) (probability * 10));
                    binSum[bin] += probability;
                    binHits[bin] += actual;
                    binCount[bin]++;
                }
            }
        }
    }

    private static Map<String, Score> compare(World world, int size) {
        List<PastCase> history = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            history.add(world.next(i, true));
        }
        Map<String, Score> scores = new HashMap<>();
        CauseRanking grouped = new CauseRanking(history, GROUPS, Set.of());
        CauseRanking ungrouped = new CauseRanking(history, UNGROUPED, Set.of());
        Map<Long, Double> frequency = probabilities(grouped.rank(Map.of()));
        for (int i = 0; i < TEST_CASES; i++) {
            PastCase test = world.next(-1, false);
            scores.computeIfAbsent("frequency", k -> new Score()).add(frequency, test.causes(), true);
            scores.computeIfAbsent("bayes", k -> new Score())
                    .add(probabilities(grouped.rank(test.observations())), test.causes(), true);
            scores.computeIfAbsent("bayes_ungrouped", k -> new Score())
                    .add(probabilities(ungrouped.rank(test.observations())), test.causes(), true);
            scores.computeIfAbsent("certainty_factors", k -> new Score())
                    .add(certaintyFactors(history, test.observations()), test.causes(), false);
            scores.computeIfAbsent("similar_cases", k -> new Score())
                    .add(similarCases(history, test.observations()), test.causes(), false);
        }
        return scores;
    }

    private static Map<Long, Double> probabilities(List<CauseScore> ranked) {
        return ranked.stream().collect(Collectors.toMap(CauseScore::getCauseId, CauseScore::getProbability));
    }

    /** MYCIN certainty factors, learned from the same cases with the same smoothing and combined two by two. */
    private static Map<Long, Double> certaintyFactors(List<PastCase> history, Map<Long, Boolean> observations) {
        Map<Long, Double> result = new HashMap<>();
        Set<Long> causes = history.stream().flatMap(c -> c.causes().stream()).collect(Collectors.toSet());
        for (Long cause : causes) {
            double prior = (history.stream().filter(c -> c.causes().contains(cause)).count() + 1.0) / (history.size() + 2);
            double combined = 0;
            for (Map.Entry<Long, Boolean> seen : observations.entrySet()) {
                List<PastCase> same = history.stream()
                        .filter(c -> seen.getValue().equals(c.observations().get(seen.getKey()))).toList();
                double posterior = (same.stream().filter(c -> c.causes().contains(cause)).count() + 2 * prior)
                        / (same.size() + 2);
                double factor = posterior >= prior ? (posterior - prior) / (1 - prior) : (posterior - prior) / prior;
                combined = combined >= 0 && factor >= 0 ? combined + factor * (1 - combined)
                        : combined <= 0 && factor <= 0 ? combined + factor * (1 + combined)
                        : (combined + factor) / (1 - Math.min(Math.abs(combined), Math.abs(factor)));
            }
            result.put(cause, combined);
        }
        return result;
    }

    /** Vote of the five most similar cases. */
    private static Map<Long, Double> similarCases(List<PastCase> history, Map<Long, Boolean> observations) {
        Map<Long, Double> votes = new HashMap<>();
        history.stream().map(c -> Map.entry(c, CaseSimilarity.between(observations, c.observations(), GROUPS)))
                .sorted(Comparator.comparingDouble((Map.Entry<PastCase, Double> e) -> -e.getValue())
                        .thenComparing(e -> e.getKey().requestId())).limit(5)
                .forEach(e -> e.getKey().causes().forEach(c -> votes.merge(c, e.getValue(), Double::sum)));
        return votes;
    }

    /** Gain of our model in each world, so that the average difference comes with its standard error. */
    private static final Map<Integer, Map<String, List<Double>>> GAINS = new HashMap<>();

    private static Map<Integer, Map<String, Score>> run(long firstSeed) {
        GAINS.clear();
        Map<Integer, Map<String, Score>> all = new HashMap<>();
        for (int size : SIZES) {
            Map<String, Score> total = all.computeIfAbsent(size, k -> new HashMap<>());
            for (int w = 0; w < WORLDS; w++) {
                Map<String, Score> world = compare(new World(firstSeed + w), size);
                double own = world.get("bayes").first / (double) TEST_CASES;
                world.forEach((method, score) -> GAINS.computeIfAbsent(size, k -> new HashMap<>())
                        .computeIfAbsent(method, k -> new ArrayList<>()).add(own - score.first / (double) TEST_CASES));
                world.forEach((method, score) -> {
                    Score sum = total.computeIfAbsent(method, k -> new Score());
                    sum.cases += score.cases;
                    sum.first += score.first;
                    sum.firstThree += score.firstThree;
                    sum.brier += score.brier;
                    for (int b = 0; b < 10; b++) {
                        sum.binSum[b] += score.binSum[b];
                        sum.binHits[b] += score.binHits[b];
                        sum.binCount[b] += score.binCount[b];
                    }
                });
            }
        }
        return all;
    }

    private static void writeCauses(Path folder, String name, Map<Integer, Map<String, Score>> results) throws IOException {
        try (PrintWriter out = open(folder.resolve(name))) {
            out.println("solved_cases,method,top1,top3,brier,calibration_error");
            for (int size : SIZES) {
                for (String method : List.of("frequency", "certainty_factors", "similar_cases", "bayes_ungrouped", "bayes")) {
                    Score s = results.get(size).get(method);
                    boolean probabilities = IntStream.of(s.binCount).sum() > 0;
                    double error = 0;
                    for (int b = 0; b < 10; b++) {
                        error += Math.abs(s.binSum[b] - s.binHits[b]) / (CAUSES * (double) s.cases);
                    }
                    out.printf(Locale.ROOT, "%d,%s,%.3f,%.3f,%s,%s%n", size, method, s.first / (double) s.cases,
                            s.firstThree / (double) s.cases, probabilities ? number(s.brier / s.cases) : "",
                            probabilities ? number(error) : "");
                }
            }
        }
    }

    private static void writeGains(Path folder) throws IOException {
        try (PrintWriter out = open(folder.resolve("gains.csv"))) {
            out.println("solved_cases,compared_with,top1_gain,standard_error");
            for (int size : SIZES) {
                for (String method : List.of("frequency", "certainty_factors", "similar_cases", "bayes_ungrouped")) {
                    List<Double> gains = GAINS.get(size).get(method);
                    double mean = gains.stream().mapToDouble(g -> g).average().orElseThrow();
                    double variance = gains.stream().mapToDouble(g -> (g - mean) * (g - mean)).sum() / (gains.size() - 1);
                    out.printf(Locale.ROOT, "%d,%s,%.4f,%.4f%n", size, method, mean, Math.sqrt(variance / gains.size()));
                }
            }
        }
    }

    private static void writeCalibration(Path folder, Map<Integer, Map<String, Score>> results) throws IOException {
        try (PrintWriter out = open(folder.resolve("calibration.csv"))) {
            out.println("solved_cases,method,mean_score,observed_share,predictions");
            for (int size : new int[] {10, 50, 200}) {
                for (String method : List.of("bayes_ungrouped", "bayes")) {
                    Score s = results.get(size).get(method);
                    for (int b = 0; b < 10; b++) {
                        if (s.binCount[b] > 0) {
                            out.printf(Locale.ROOT, "%d,%s,%.3f,%.3f,%d%n", size, method, s.binSum[b] / s.binCount[b],
                                    s.binHits[b] / (double) s.binCount[b], s.binCount[b]);
                        }
                    }
                }
            }
        }
    }

    /**
     * Does the 95% interval contain the true success rate 95% of the time? "dependent" gives each machine (about five
     * repairs each) its own success rate around the average, which the model does not know about.
     */
    private static void writeReliability(Path folder) throws IOException {
        Random random = new Random(7);
        Well19937c generator = new Well19937c(11);
        int trials = 20000;
        try (PrintWriter out = open(folder.resolve("reliability.csv"))) {
            out.println("repairs,coverage,coverage_dependent,interval_width,error_model,error_raw_frequency,"
                    + "error_right_expert,error_wrong_expert");
            for (int repairs : new int[] {1, 2, 5, 10, 20, 50, 100}) {
                double covered = 0, dependent = 0, width = 0, model = 0, raw = 0, right = 0, wrong = 0;
                for (int t = 0; t < trials; t++) {
                    double rate = random.nextDouble();
                    int success = 0, clustered = 0;
                    double machine = rate;
                    for (int r = 0; r < repairs; r++) {
                        success += random.nextDouble() < rate ? 1 : 0;
                        if (r % 5 == 0) {
                            machine = new BetaDistribution(generator, 4 * rate + 1e-3, 4 * (1 - rate) + 1e-3).sample();
                        }
                        clustered += random.nextDouble() < machine ? 1 : 0;
                    }
                    Reliability estimate = Reliability.of(success, 0, repairs - success, 0.5);
                    Reliability grouped = Reliability.of(clustered, 0, repairs - clustered, 0.5);
                    covered += estimate.getLow() <= rate && rate <= estimate.getHigh() ? 1 : 0;
                    dependent += grouped.getLow() <= rate && rate <= grouped.getHigh() ? 1 : 0;
                    width += estimate.getHigh() - estimate.getLow();
                    model += Math.abs(estimate.getFullEstimate() - rate);
                    raw += Math.abs(success / (double) repairs - rate);
                    double informed = rate >= 0.5 ? 0.8 : 0.2;
                    right += Math.abs(Reliability.of(success, 0, repairs - success, informed).getFullEstimate() - rate);
                    wrong += Math.abs(Reliability.of(success, 0, repairs - success, 1 - informed).getFullEstimate() - rate);
                }
                out.printf(Locale.ROOT, "%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f%n", repairs, covered / trials,
                        dependent / trials, width / trials, model / trials, raw / trials, right / trials, wrong / trials);
            }
        }
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }

    private static PrintWriter open(Path file) throws IOException {
        return new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8));
    }

    public static void main(String[] args) throws IOException {
        Path folder = Files.createDirectories(Path.of(args.length > 0 ? args[0] : "docs/evaluation"));
        writeCauses(folder, "causes_tuning.csv", run(1_000));
        Map<Integer, Map<String, Score>> test = run(900_000);
        writeCauses(folder, "causes_test.csv", test);
        writeGains(folder);
        writeCalibration(folder, test);
        writeReliability(folder);
    }
}
