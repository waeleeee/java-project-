package knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CauseRankingTest {
    private static final Long GASKET = 1L;
    private static final Long VALVE = 2L;
    private static final Long RINGS = 3L;
    private static final Long PRESSURE_DROP = 10L;
    private static final Long HISSING = 11L;
    private static final Long AIR_FELT = 12L;
    private static final Long OIL_MIST = 13L;
    private static final Map<Long, String> PHENOMENA = Map.of(PRESSURE_DROP, "pressure", HISSING, "air leak",
            AIR_FELT, "air leak", OIL_MIST, "oil");

    private final List<PastCase> history = new ArrayList<>();

    private void past(int times, Set<Long> causes, Map<Long, Boolean> observations) {
        for (int i = 0; i < times; i++) {
            history.add(new PastCase((long) history.size(), observations, causes));
        }
    }

    private CauseRanking compressorHistory(Set<Long> ruledOut) {
        history.clear();
        past(8, Set.of(GASKET), Map.of(PRESSURE_DROP, true, HISSING, true, AIR_FELT, true, OIL_MIST, false));
        past(6, Set.of(VALVE), Map.of(PRESSURE_DROP, true, HISSING, false, AIR_FELT, false, OIL_MIST, false));
        past(4, Set.of(RINGS), Map.of(PRESSURE_DROP, true, HISSING, false, AIR_FELT, false, OIL_MIST, true));
        return new CauseRanking(history, PHENOMENA, ruledOut);
    }

    private static double score(List<CauseScore> scores, Long cause) {
        return scores.stream().filter(s -> s.getCauseId().equals(cause)).findFirst().orElseThrow().getProbability();
    }

    @Test
    void calculatesTheScoreOfOneCauseAsDoneByHand() {
        past(3, Set.of(GASKET), Map.of(HISSING, true));
        past(1, Set.of(VALVE), Map.of(HISSING, false));
        // prior odds 4/2; symptom given gasket 4/5, otherwise 1/3 -> odds 2 * 2.4 = 4.8 -> 4.8/5.8
        double probability = score(new CauseRanking(history, PHENOMENA, Set.of()).rank(Map.of(HISSING, true)), GASKET);
        assertEquals(4.8 / 5.8, probability, 1e-9);
    }

    @Test
    void symptomsOfTheSamePhenomenonShareOneVote() {
        CauseRanking ranking = compressorHistory(Set.of());
        double one = score(ranking.rank(Map.of(HISSING, true)), GASKET);
        double two = score(ranking.rank(Map.of(HISSING, true, AIR_FELT, true)), GASKET);
        assertEquals(one, two, 1e-9);

        Map<Long, String> ungrouped = Map.of(HISSING, "a", AIR_FELT, "b");
        double counted = score(new CauseRanking(history, ungrouped, Set.of())
                .rank(Map.of(HISSING, true, AIR_FELT, true)), GASKET);
        assertTrue(counted > two, "Without grouping, a repeated symptom inflates the score");
    }

    @Test
    void uncheckedSymptomsAreNotTreatedAsAbsent() {
        CauseRanking ranking = compressorHistory(Set.of());
        double unchecked = score(ranking.rank(Map.of(PRESSURE_DROP, true)), GASKET);
        double absent = score(ranking.rank(Map.of(PRESSURE_DROP, true, HISSING, false)), GASKET);
        assertTrue(unchecked > absent);
    }

    @Test
    void severalCausesPerCaseCountOncePerModel() {
        past(1, Set.of(GASKET), Map.of());
        past(1, Set.of(GASKET, VALVE), Map.of());
        past(1, Set.of(VALVE), Map.of());
        List<CauseScore> scores = new CauseRanking(history, PHENOMENA, Set.of()).rank(Map.of());
        for (CauseScore score : scores) {
            assertEquals(3, score.getCases());
            assertEquals(2, score.getCasesWithCause());
            assertEquals(3 / 5.0, score.getProbability(), 1e-9);
        }
    }

    @Test
    void rulingOutACauseLearnsOnlyFromCasesWithoutIt() {
        CauseRanking ranking = compressorHistory(Set.of(GASKET));
        assertEquals(10, ranking.size());
        List<CauseScore> scores = ranking.rank(Map.of(PRESSURE_DROP, true));
        assertEquals(List.of(VALVE, RINGS), scores.stream().map(CauseScore::getCauseId).toList());
    }

    @Test
    void suggestsTheCheckThatSeparatesTheTwoLeadingCauses() {
        CauseRanking ranking = compressorHistory(Set.of(GASKET));
        assertEquals(OIL_MIST, ranking.bestNextCheck(Set.of(PRESSURE_DROP), VALVE, RINGS));
        assertNull(ranking.bestNextCheck(Set.of(OIL_MIST), VALVE, RINGS));
    }

    @Test
    void similarityCountsEachPhenomenonOnce() {
        Map<Long, Boolean> current = Map.of(PRESSURE_DROP, true, HISSING, true);
        assertEquals(1, CaseSimilarity.between(current, current, PHENOMENA), 1e-9);
        assertEquals(0.75, CaseSimilarity.between(current, Map.of(PRESSURE_DROP, true, AIR_FELT, true), PHENOMENA), 1e-9);
        assertEquals(0.5, CaseSimilarity.between(current, Map.of(PRESSURE_DROP, true, HISSING, false), PHENOMENA), 1e-9);
        assertEquals(0, CaseSimilarity.between(Map.of(), Map.of(), PHENOMENA), 1e-9);
    }
}
