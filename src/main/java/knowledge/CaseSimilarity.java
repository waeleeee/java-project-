package knowledge;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Case-Based Reasoning retrieval: how alike are the symptoms of two requests? */
public final class CaseSimilarity {
    private CaseSimilarity() {
    }

    /**
     * Share of observed phenomena the two cases have in common (0 to 1). The same symptom counts fully; a different
     * symptom of the same phenomenon counts half. Each phenomenon counts once however many symptoms describe it.
     */
    public static double between(Map<Long, Boolean> first, Map<Long, Boolean> second, Map<Long, String> phenomena) {
        Set<Long> a = present(first);
        Set<Long> b = present(second);
        Set<String> phenomenaA = a.stream().map(s -> phenomena.getOrDefault(s, "symptom-" + s)).collect(Collectors.toSet());
        Set<String> phenomenaB = b.stream().map(s -> phenomena.getOrDefault(s, "symptom-" + s)).collect(Collectors.toSet());
        Set<String> exact = a.stream().filter(b::contains).map(s -> phenomena.getOrDefault(s, "symptom-" + s))
                .collect(Collectors.toSet());
        Set<String> union = new HashSet<>(phenomenaA);
        union.addAll(phenomenaB);
        if (union.isEmpty()) {
            return 0;
        }
        double common = 0;
        for (String phenomenon : union) {
            if (exact.contains(phenomenon)) {
                common += 1;
            } else if (phenomenaA.contains(phenomenon) && phenomenaB.contains(phenomenon)) {
                common += 0.5;
            }
        }
        return common / union.size();
    }

    private static Set<Long> present(Map<Long, Boolean> observations) {
        return observations.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }
}
