package knowledge;

import java.util.Map;
import java.util.Set;

/**
 * One solved request used to learn: symptoms that were checked (true = present, false = absent) and every confirmed
 * cause. A symptom missing from the map was not checked.
 */
public record PastCase(Long requestId, Map<Long, Boolean> observations, Set<Long> causes) {
}
