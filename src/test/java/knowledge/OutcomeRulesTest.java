package knowledge;

import static enums.Outcome.FAILED;
import static enums.Outcome.FULL_SUCCESS;
import static enums.Outcome.INCONCLUSIVE;
import static enums.Outcome.PARTIAL_SUCCESS;
import static enums.Outcome.PROBLEM_RETURNED;
import static enums.RecurrenceAssessment.DIFFERENT_FAULT;
import static enums.RecurrenceAssessment.SAME_FAULT;
import static enums.RecurrenceAssessment.UNCLEAR;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import enums.ImmediateResult;
import enums.RecurrenceAssessment;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class OutcomeRulesTest {
    private static final LocalDate END = LocalDate.of(2027, 1, 15);

    @Test
    void theTechnicianAloneCannotEstablishAFullSuccess() {
        assertNull(OutcomeRules.establishedByTechnician(ImmediateResult.FULL));
        assertNull(OutcomeRules.establishedByTechnician(ImmediateResult.UNSURE));
        assertEquals(PARTIAL_SUCCESS, OutcomeRules.establishedByTechnician(ImmediateResult.PARTIAL));
        assertEquals(FAILED, OutcomeRules.establishedByTechnician(ImmediateResult.NONE));
    }

    @Test
    void fullSuccessNeedsAnotherPersonAfterTheObservationPeriod() {
        assertDoesNotThrow(() -> OutcomeRules.requireSupportForFullSuccess(1L, 2L, END, END));
        assertThrows(IllegalArgumentException.class,
                () -> OutcomeRules.requireSupportForFullSuccess(1L, 1L, END, END));
        assertThrows(IllegalArgumentException.class,
                () -> OutcomeRules.requireSupportForFullSuccess(1L, 2L, END, END.minusDays(1)));
        assertThrows(IllegalArgumentException.class,
                () -> OutcomeRules.requireSupportForFullSuccess(1L, 2L, null, END));
    }

    @Test
    void aReturnAfterTheObservationPeriodNeverCancelsTheSuccess() {
        assertNull(OutcomeRules.afterRuling(SAME_FAULT, false, true, ImmediateResult.FULL, FULL_SUCCESS));
        assertNull(OutcomeRules.afterRuling(SAME_FAULT, false, true, ImmediateResult.FULL, null));
    }

    @Test
    void rulingsWithinTheObservationPeriod() {
        assertEquals(PROBLEM_RETURNED, OutcomeRules.afterRuling(SAME_FAULT, true, false, ImmediateResult.FULL, null));
        assertEquals(PROBLEM_RETURNED,
                OutcomeRules.afterRuling(SAME_FAULT, true, true, ImmediateResult.FULL, FULL_SUCCESS));
        assertNull(OutcomeRules.afterRuling(SAME_FAULT, true, true, ImmediateResult.FULL, PROBLEM_RETURNED));
        assertNull(OutcomeRules.afterRuling(DIFFERENT_FAULT, true, false, ImmediateResult.FULL, null));
        assertEquals(FULL_SUCCESS, OutcomeRules.afterRuling(DIFFERENT_FAULT, true, true, ImmediateResult.FULL, null));
        assertNull(OutcomeRules.afterRuling(DIFFERENT_FAULT, true, true, ImmediateResult.PARTIAL, PARTIAL_SUCCESS));
        assertEquals(INCONCLUSIVE, OutcomeRules.afterRuling(UNCLEAR, true, false, ImmediateResult.FULL, null));
        assertThrows(IllegalArgumentException.class, () -> OutcomeRules.afterRuling(RecurrenceAssessment.PENDING,
                true, false, ImmediateResult.FULL, null));
    }
}
