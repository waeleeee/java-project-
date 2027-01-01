package knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Expected values were calculated by hand (estimates) and by numerical integration (intervals). */
class ReliabilityTest {
    private static final double EXACT = 1e-9;
    private static final double INTERVAL = 0.001;

    @Test
    void outcomeEstimatesAddUpToOneAndPartialsKeepTheirOwnCategory() {
        Reliability r = Reliability.of(6, 3, 1, 0.5);
        assertEquals(7 / 12.0, r.getFullEstimate(), EXACT);
        assertEquals(3.5 / 12, r.getPartialEstimate(), EXACT);
        assertEquals(1.5 / 12, r.getFailedEstimate(), EXACT);
        assertEquals(1, r.getFullEstimate() + r.getPartialEstimate() + r.getFailedEstimate(), EXACT);
        assertEquals(0.308, r.getLow(), INTERVAL);
        assertEquals(0.833, r.getHigh(), INTERVAL);
    }

    @Test
    void sameEstimateButDifferentUncertaintyForNoEvidenceAndConflictingEvidence() {
        Reliability unknown = Reliability.of(0, 0, 0, 0.5);
        Reliability conflict = Reliability.of(5, 0, 5, 0.5);
        assertEquals(unknown.getFullEstimate(), conflict.getFullEstimate(), EXACT);
        assertEquals(0.025, unknown.getLow(), INTERVAL);
        assertEquals(0.975, unknown.getHigh(), INTERVAL);
        assertEquals(0.234, conflict.getLow(), INTERVAL);
        assertEquals(0.766, conflict.getHigh(), INTERVAL);
        assertEquals("No results yet", unknown.getEvidenceLabel());
        assertEquals("Conflicting results", conflict.getEvidenceLabel());
    }

    @Test
    void moreEvidenceNarrowsTheInterval() {
        Reliability few = Reliability.of(6, 3, 1, 0.5);
        Reliability many = Reliability.of(60, 30, 10, 0.5);
        assertEquals(0.502, many.getLow(), INTERVAL);
        assertEquals(0.691, many.getHigh(), INTERVAL);
        assertTrue(many.getHigh() - many.getLow() < few.getHigh() - few.getLow());
        assertEquals("Strong evidence", many.getEvidenceLabel());
    }

    @Test
    void expertOpinionFadesAsResultsArrive() {
        assertEquals(0.8, Reliability.of(0, 0, 0, 0.8).getFullEstimate(), EXACT);
        double influenceWithOneRepair = Reliability.of(1, 0, 0, 0.8).getFullEstimate()
                - Reliability.of(1, 0, 0, 0.5).getFullEstimate();
        double influenceWithTenRepairs = Reliability.of(9, 0, 1, 0.8).getFullEstimate()
                - Reliability.of(9, 0, 1, 0.5).getFullEstimate();
        assertEquals(0.2, influenceWithOneRepair, EXACT);
        assertEquals(0.05, influenceWithTenRepairs, EXACT);
        assertEquals("No results yet", Reliability.of(0, 0, 0, 0.8).getEvidenceLabel());
    }

    @Test
    void matchesTheSubjectiveLogicReading() {
        double belief = 3 / 6.0;
        double uncertaintyMass = Reliability.PRIOR_WEIGHT / 6.0;
        assertEquals(belief + 0.8 * uncertaintyMass, Reliability.of(3, 0, 1, 0.8).getFullEstimate(), EXACT);
    }

    @Test
    void oneFailureIsNotAConflict() {
        assertFalse(Reliability.of(3, 0, 1, 0.5).isConflicting());
    }

    @Test
    void rejectsImpossibleInput() {
        assertThrows(IllegalArgumentException.class, () -> Reliability.of(-1, 0, 0, 0.5));
        assertThrows(IllegalArgumentException.class, () -> Reliability.of(1, 0, 0, 1));
    }
}
