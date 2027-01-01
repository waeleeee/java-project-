package knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ProblemTextTest {
    private static final List<String> PAST = List.of(
            "Compressor leaks air, hissing near the outlet", "Oil in the air line, worn piston rings",
            "Conveyor grinds, hot motor bearing");

    @Test
    void differentFormsOfAWordAreTheSameWord() {
        assertEquals(ProblemText.words("leak"), ProblemText.words("Leaking"));
        assertEquals(ProblemText.words("stop"), ProblemText.words("stopped"));
        assertEquals(ProblemText.words("pressure drops"), ProblemText.words("Pressure falls"));
        assertEquals(List.of(), ProblemText.words("It is not 7 %"));
        assertEquals(List.of(), ProblemText.words(null));
    }

    @Test
    void theClosestProblemIsFoundInEnglishAndInFrench() {
        for (String question : List.of("air leak with a hiss", "fuite d'air, sifflement à la sortie")) {
            double[] found = ProblemText.similarities(question, PAST);
            assertTrue(found[0] > found[1] && found[0] > found[2], question);
        }
    }

    @Test
    void similarityStaysBetweenNothingAndIdentical() {
        double[] same = ProblemText.similarities(PAST.get(0), PAST);
        assertEquals(1, same[0], 1e-9);
        assertEquals(0, ProblemText.similarities("door handle", PAST)[2]);
        assertEquals(0, ProblemText.similarities("", PAST)[0]);
        assertEquals(0, ProblemText.similarities("leak", List.of()).length);
    }

    @Test
    void aSymptomIsRecognisedOnlyWhenMostOfItIsSaid() {
        assertTrue(ProblemText.mentions("There is hissing at the outlet", "Hissing near the outlet"));
        assertTrue(ProblemText.mentions("The pressure falls quickly", "Pressure drops during use"));
        assertFalse(ProblemText.mentions("The motor is new", "Motor does not restart at low pressure"));
        assertFalse(ProblemText.mentions("anything", ""));
    }

    @Test
    void oneTypingMistakeIsAcceptedInLongWordsOnly() {
        assertTrue(ProblemText.alike("filter", "filtr"));
        assertTrue(ProblemText.alike("presure", "pressure"));
        assertFalse(ProblemText.alike("belt", "bolt"));
        assertFalse(ProblemText.alike("motor", "meter"));
        assertEquals(1, ProblemText.share("le filtre indicateur admission rouge", "Intake filter indicator is red"));
        assertEquals(0, ProblemText.share("hello", "Intake filter indicator is red"));
    }
}
