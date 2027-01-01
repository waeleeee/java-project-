package util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Chooses the built-in illustration (assets/img/machines) for a machine that has no photo. */
public final class MachinePicture {
    private static final String OTHER = "machine";
    private static final Map<String, List<String>> WORDS = new LinkedHashMap<>();

    static {
        WORDS.put("compressor", List.of("compress"));
        WORDS.put("conveyor", List.of("convey", "convoy"));
        WORDS.put("cooling", List.of("air condition", "air-condition", "hvac", "climatis", "chiller", "heat pump"));
        WORDS.put("generator", List.of("generator", "genset", "electrog", "électrog"));
        WORDS.put("forklift", List.of("forklift", "fork lift", "lift truck", "chariot"));
        WORDS.put("printer", List.of("printer", "copier", "imprimante"));
    }

    private MachinePicture() {
    }

    /** The type decides; the name of the machine is only used when the type says nothing. */
    public static String illustration(String typeName, String machineName) {
        String found = match(typeName);
        return found != null ? found : match(machineName) != null ? match(machineName) : OTHER;
    }

    private static String match(String text) {
        if (text == null) {
            return null;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        return WORDS.entrySet().stream().filter(e -> e.getValue().stream().anyMatch(lower::contains))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }
}
