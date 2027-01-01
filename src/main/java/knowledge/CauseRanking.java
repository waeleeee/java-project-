package knowledge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import knowledge.CauseScore.Contribution;

/**
 * Ranks possible causes with one yes/no naive Bayes model per cause.
 *
 * <p>Separate models allow several causes on one request: each past case counts once in every model, so the scores do
 * not add up to 100%. Naive Bayes assumes symptoms are independent once the cause is known. Symptoms describing the
 * same phenomenon break that assumption, so together they share a single vote. Unchecked symptoms are ignored.
 */
public final class CauseRanking {
    private final List<PastCase> cases;
    private final Map<Long, String> phenomena;

    /**
     * @param history   solved cases for the same type of equipment
     * @param phenomena phenomenon of each symptom
     * @param ruledOut  causes excluded on this request; learning then uses only cases without them
     */
    public CauseRanking(List<PastCase> history, Map<Long, String> phenomena, Set<Long> ruledOut) {
        this.cases = history.stream().filter(c -> c.causes().stream().noneMatch(ruledOut::contains)).toList();
        this.phenomena = phenomena;
    }

    public int size() {
        return cases.size();
    }

    public List<CauseScore> rank(Map<Long, Boolean> observations) {
        Map<String, Integer> votes = new HashMap<>();
        observations.keySet().forEach(symptom -> votes.merge(phenomenon(symptom), 1, Integer::sum));
        List<CauseScore> scores = new ArrayList<>();
        for (Long cause : causes()) {
            int with = (int) cases.stream().filter(c -> c.causes().contains(cause)).count();
            double logOdds = Math.log((with + 1.0) / (cases.size() - with + 1.0));
            List<Contribution> contributions = new ArrayList<>();
            for (Map.Entry<Long, Boolean> seen : observations.entrySet()) {
                double ifCause = presence(seen.getKey(), cause, true);
                double ifNot = presence(seen.getKey(), cause, false);
                double ratio = seen.getValue() ? Math.log(ifCause / ifNot) : Math.log((1 - ifCause) / (1 - ifNot));
                double weight = ratio / votes.get(phenomenon(seen.getKey()));
                logOdds += weight;
                contributions.add(new Contribution(seen.getKey(), seen.getValue(), weight));
            }
            contributions.sort(Comparator.comparingDouble((Contribution c) -> -Math.abs(c.weight())));
            scores.add(new CauseScore(cause, 1 / (1 + Math.exp(-logOdds)), with, cases.size(), contributions));
        }
        scores.sort(Comparator.comparingDouble(CauseScore::getProbability).reversed()
                .thenComparing(CauseScore::getCauseId));
        return scores;
    }

    /** The unchecked symptom that best tells two causes apart, or null when none separates them clearly. */
    public Long bestNextCheck(Set<Long> alreadyChecked, Long firstCause, Long secondCause) {
        Set<Long> symptoms = new TreeSet<>();
        cases.forEach(c -> symptoms.addAll(c.observations().keySet()));
        symptoms.removeAll(alreadyChecked);
        Long best = null;
        double bestGap = 0.2;
        for (Long symptom : symptoms) {
            double gap = Math.abs(presence(symptom, firstCause, true) - presence(symptom, secondCause, true));
            if (gap > bestGap) {
                best = symptom;
                bestGap = gap;
            }
        }
        return best;
    }

    private Set<Long> causes() {
        Set<Long> causes = new TreeSet<>();
        cases.forEach(c -> causes.addAll(c.causes()));
        return causes;
    }

    /** Smoothed share of cases showing the symptom, among cases with (or without) the cause where it was checked. */
    private double presence(Long symptom, Long cause, boolean withCause) {
        int checked = 0;
        int present = 0;
        for (PastCase c : cases) {
            Boolean seen = c.observations().get(symptom);
            if (seen != null && c.causes().contains(cause) == withCause) {
                checked++;
                present += seen ? 1 : 0;
            }
        }
        return (present + 1.0) / (checked + 2.0);
    }

    private String phenomenon(Long symptom) {
        return phenomena.getOrDefault(symptom, "symptom-" + symptom);
    }
}
