package util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LangTest {
    private static final Pattern PAGE_TEXT = Pattern.compile("\\btr(?:\\[|\\.of\\()\\s*(?:'((?:[^'\\\\]|\\\\.)*)'|\"([^\"]*)\")");
    private static final Pattern JAVA_TEXT = Pattern.compile("Lang\\.t\\(\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern REPORT_HEADINGS = Pattern.compile("(?:new String\\[]\\{|String\\[] headers = \\{|new (?:Kpi|MetricRow)\\()([^{};]*)");
    private static final Pattern QUOTED = Pattern.compile("\"([A-Z][^\"]*)\"");
    private static final Pattern LABEL = Pattern.compile("^ +[A-Z_]+\\(\"([^\"]+)\"\\)[,;]", Pattern.MULTILINE);
    private final Lang french = Lang.FRENCH;

    @AfterEach
    void forgetTheLanguage() {
        Lang.reset();
    }

    @Test
    void choosesFrenchOnlyForFrenchReaders() {
        assertSame(Lang.FRENCH, Lang.named("fr"));
        assertSame(Lang.FRENCH, Lang.named("fr-TN,fr;q=0.9,en;q=0.8"));
        assertSame(Lang.ENGLISH, Lang.named("en-US,fr;q=0.5"));
        assertSame(Lang.ENGLISH, Lang.named(null));
        assertSame(Lang.ENGLISH, Lang.current());
    }

    @Test
    void translatesFixedTextsAndFillsInValues() {
        assertEquals("Tableau de bord", french.get("Dashboard"));
        assertEquals("Page 2 sur 7", french.of("Page {0} of {1}", 2, 7));
        assertEquals("Page 2 of 7", Lang.t("Page {0} of {1}", 2, 7));
        Lang.use(french);
        assertEquals("Page 2 sur 7", Lang.t("Page {0} of {1}", 2, 7));
        assertEquals("vendredi 1 janvier 2027", french.date(LocalDate.of(2027, 1, 1), "EEEE d MMMM yyyy"));
    }

    @Test
    void keepsWhatItDoesNotKnow() {
        assertEquals("Pump 7 is wet", french.get("Pump 7 is wet"));
        assertEquals("Pump 7 is wet", french.message("Pump 7 is wet"));
        assertEquals("Fixed by Wael -> ok", french.written("Fixed by Wael -> ok"));
        assertNull(french.get(null));
        assertNull(french.message(null));
        assertNull(french.written(null));
    }

    @Test
    void translatesStepsLineByLine() {
        assertEquals("1. Consigner l’alimentation.\n2. Call Sami", french.get("1. Lock out the power.\n2. Call Sami"));
    }

    @Test
    void translatesMessagesThatWereStoredInEnglish() {
        assertEquals("La demande «\u00a0Pump\u00a0» (haute) a dépassé son échéance du 2027-01-01 08:00.",
                french.message("Request \"Pump\" (HIGH) passed its SLA due time 2027-01-01 08:00."));
        assertEquals("Votre demande «\u00a0Pump\u00a0» est maintenant refusée. Motif\u00a0: double",
                french.message("Your request \"Pump\" is now rejected. Reason: double"));
        assertEquals("opérationnel → en maintenance", french.message("OPERATIONAL -> UNDER_MAINTENANCE"));
        assertEquals("Demande n°\u00a012", french.message("Request #12"));
        assertEquals("Champ obligatoire\u00a0: La cause", french.message("The cause is required"));
        assertEquals("3 nouvelles demandes à examiner", french.message("3 new requests to review"));
        assertEquals("Préventif\u00a0: Oil - échéance 2027-01-05", french.written("Preventive: Oil - due 2027-01-05"));
        assertEquals("Remplacer le joint de sortie (Joint de sortie usé). Résolu\u00a0: 7 bar",
                french.written("Replace the outlet gasket (Worn outlet gasket). Solved: 7 bar"));
        assertEquals("The cause is required", Lang.ENGLISH.message("The cause is required"));
    }

    @Test
    void everyTextOfTheInterfaceHasAFrenchVersion() throws IOException {
        Set<String> missing = new TreeSet<>();
        for (Path file : files("src/main/webapp/WEB-INF/views")) {
            Matcher text = PAGE_TEXT.matcher(Files.readString(file));
            while (text.find()) {
                check(text.group(1) != null ? text.group(1).replace("\\'", "'") : text.group(2), file, missing);
            }
        }
        for (Path file : files("src/main/java")) {
            String source = Files.readString(file).replaceAll("\"\\s*\\R\\s*\\+ \"", "");
            Matcher text = JAVA_TEXT.matcher(source);
            while (text.find()) {
                check(text.group(1).replace("\\\"", "\""), file, missing);
            }
            if (file.getFileName().toString().startsWith("Report")) {
                Matcher headings = REPORT_HEADINGS.matcher(source);
                while (headings.find()) {
                    Matcher heading = QUOTED.matcher(headings.group(1));
                    while (heading.find()) {
                        check(heading.group(1), file, missing);
                    }
                }
            }
            if (file.toString().contains("enums")) {
                Matcher label = LABEL.matcher(source);
                while (label.find()) {
                    check(label.group(1), file, missing);
                }
            }
        }
        assertEquals(Set.of(), missing);
    }

    private void check(String english, Path file, Set<String> missing) {
        if (!french.has(english)) {
            missing.add(file.getFileName() + ": " + english);
        }
    }

    private static Iterable<Path> files(String folder) throws IOException {
        try (Stream<Path> all = Files.walk(Path.of(folder))) {
            return all.filter(Files::isRegularFile).toList();
        }
    }
}
