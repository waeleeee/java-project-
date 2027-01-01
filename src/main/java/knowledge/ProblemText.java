package knowledge;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Compares problems by the words used to describe them (TF-IDF and cosine), so that past cases can be found before any
 * symptom has been checked. Everyday French maintenance words are read as their English equivalent, and a few English
 * words as the one used most ("falls", "loses" and "baisse" all mean "drop").
 */
public final class ProblemText {
    private static final Set<String> IGNORED = Set.of("the", "and", "for", "with", "when", "while", "this", "that",
            "from", "after", "before", "since", "every", "time", "very", "not", "does", "was", "were", "has", "have",
            "are", "its", "but", "than", "then", "there", "under", "near", "too", "often", "less", "more", "again", "all",
            "use", "used", "bar", "below", "minutes", "during", "few", "last", "see", "seen", "feel", "felt", "les", "des", "une", "est", "avec", "dans",
            "pour", "sur", "pas", "qui", "que", "apres", "avant", "quand", "tres", "simulated", "case", "test");
    private static final Map<String, String> SAME_WORDS = sameWords();

    private ProblemText() {
    }

    private static Map<String, String> sameWords() {
        String pairs = "fuite leak;fuit leak;bruit noise;bruyant noise;huile oil;eau water;pression pressure;moteur motor;"
                + "courroie belt;tapis belt;chaud hot;chauffe hot;surchauffe hot;froid cold;panne stop;arrete stop;arret stop;"
                + "bloque stop;bourrage jam;papier paper;frein brake;batterie battery;filtre filter;joint gasket;"
                + "roulement bearing;demarre start;demarrage start;redemarre restart;lent slow;lentement slow;baisse drop;"
                + "chute drop;sifflement hiss;siffle hiss;fumee smoke;odeur smell;vide empty;casse broken;use worn;"
                + "vibration vibration;vibre vibration;grince grind;rouleau roller;climatisation cooling;compresseur compressor;"
                + "chariot forklift;imprimante printer;convoyeur conveyor;sortie outlet;"
                + "rouge red;indicateur indicator;admission intake;main hand;glace ice;givre ice;tuyau pipe;brouillard mist;"
                + "monte build;courroie belt;7ess noise;7es noise;skhoun hot;s5oun hot;zit oil;hwa air;tnaffes leak;tsayel leak;"
                + "we9fet stop;wa9fet stop;"
                + "fall drop;falls drop;falling drop;lose drop;loses drop;losing drop;loss drop";
        Map<String, String> words = new HashMap<>();
        for (String pair : pairs.split(";")) {
            String[] word = pair.split(" ");
            words.put(word[0], stem(word[1]));
        }
        return Map.copyOf(words);
    }

    /** Meaningful words of a text, reduced to a common form: "Leaking", "leaks" and "fuite" all give "leak". */
    public static List<String> words(String text) {
        List<String> words = new ArrayList<>();
        if (text == null) {
            return words;
        }
        String plain = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        for (String word : plain.split("[^\\p{L}\\p{N}]+")) {
            if (word.length() >= 3 && word.chars().anyMatch(Character::isLetter) && !IGNORED.contains(word)) {
                words.add(SAME_WORDS.getOrDefault(word, stem(word)));
            }
        }
        return words;
    }

    private static String stem(String word) {
        String stem = word;
        for (String ending : new String[] {"ing", "ed", "es", "s", "y"}) {
            if (stem.length() - ending.length() >= 3 && stem.endsWith(ending) && !stem.endsWith("ss")) {
                stem = stem.substring(0, stem.length() - ending.length());
                break;
            }
        }
        int last = stem.length() - 1;
        if (last >= 3 && stem.charAt(last) == stem.charAt(last - 1) && "ls".indexOf(stem.charAt(last)) < 0) {
            return stem.substring(0, last); // stopped -> stopp -> stop
        }
        return stem.length() > 4 && stem.endsWith("e") ? stem.substring(0, last) : stem;
    }

    /** True when most of the words of a symptom appear in the text. */
    public static boolean mentions(String text, String symptom) {
        double share = share(text, symptom);
        return share == 1 || (share >= 0.6 && share * new HashSet<>(words(symptom)).size() >= 2);
    }

    /** Part of the words of a symptom that appear in the text, from 0 to 1. */
    public static double share(String text, String symptom) {
        Set<String> wanted = new HashSet<>(words(symptom));
        Set<String> said = new HashSet<>(words(text));
        long found = wanted.stream().filter(w -> said.stream().anyMatch(s -> alike(s, w))).count();
        return wanted.isEmpty() ? 0 : (double) found / wanted.size();
    }

    /** The same word, or a longer one with a single typing mistake. */
    public static boolean alike(String one, String other) {
        String first = one.replaceAll("(.)\\1", "$1"); // a doubled letter is the most common mistake
        String second = other.replaceAll("(.)\\1", "$1");
        if (first.equals(second)) {
            return true;
        }
        int shorter = Math.min(first.length(), second.length());
        if (shorter < 5 || Math.abs(first.length() - second.length()) > 1) {
            return false;
        }
        int start = 0;
        while (start < shorter && first.charAt(start) == second.charAt(start)) {
            start++;
        }
        int end = 0;
        while (end < shorter - start
                && first.charAt(first.length() - 1 - end) == second.charAt(second.length() - 1 - end)) {
            end++;
        }
        return Math.max(first.length(), second.length()) - start - end <= 1;
    }

    /** How close each document is to the query, from 0 (nothing in common) to 1. Rare words count more. */
    public static double[] similarities(String query, List<String> documents) {
        List<Map<String, Integer>> counts = documents.stream().map(ProblemText::count).toList();
        Map<String, Integer> frequency = new HashMap<>();
        counts.forEach(c -> c.keySet().forEach(word -> frequency.merge(word, 1, Integer::sum)));
        Map<String, Integer> asked = count(query);
        double[] result = new double[documents.size()];
        for (int i = 0; i < result.length; i++) {
            Map<String, Integer> document = counts.get(i);
            double common = 0;
            for (Map.Entry<String, Integer> word : asked.entrySet()) {
                common += weight(word.getKey(), word.getValue(), frequency, documents.size())
                        * weight(word.getKey(), document.getOrDefault(word.getKey(), 0), frequency, documents.size());
            }
            double size = norm(asked, frequency, documents.size()) * norm(document, frequency, documents.size());
            result[i] = size == 0 ? 0 : Math.min(1, common / size);
        }
        return result;
    }

    private static Map<String, Integer> count(String text) {
        Map<String, Integer> count = new HashMap<>();
        words(text).forEach(word -> count.merge(word, 1, Integer::sum));
        return count;
    }

    private static double weight(String word, int times, Map<String, Integer> frequency, int documents) {
        return times == 0 ? 0 : (1 + Math.log(times)) * Math.log(1 + (double) documents / (1 + frequency.getOrDefault(word, 0)));
    }

    private static double norm(Map<String, Integer> words, Map<String, Integer> frequency, int documents) {
        return Math.sqrt(words.entrySet().stream()
                .mapToDouble(e -> Math.pow(weight(e.getKey(), e.getValue(), frequency, documents), 2)).sum());
    }
}
