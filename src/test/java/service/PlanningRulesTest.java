package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class PlanningRulesTest {
    private final LocalDateTime start = LocalDateTime.of(2026, 12, 27, 9, 0);

    @Test
    void buildsDefaultAndCustomBookingEndTimes() {
        assertEquals(start.plusHours(2), PlanningRules.plannedEnd(start, PlanningRules.DEFAULT_DURATION_MINUTES));
        assertEquals(start.plusMinutes(45), PlanningRules.plannedEnd(start, 45));
    }

    @Test
    void overlappingWindowsUseHalfOpenIntervals() {
        assertTrue(PlanningRules.overlaps(start, start.plusHours(2),
                start.plusHours(1), start.plusHours(3)));
        assertFalse(PlanningRules.overlaps(start, start.plusHours(2),
                start.plusHours(2), start.plusHours(3)));
    }

    @Test
    void invalidDurationsAndBlankChangeReasonsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> PlanningRules.plannedEnd(start, 0));
        assertThrows(IllegalArgumentException.class,
                () -> PlanningRules.plannedEnd(start, PlanningRules.MAX_DURATION_MINUTES + 1));
        assertThrows(IllegalArgumentException.class, () -> PlanningRules.requireReason("  "));
        assertThrows(IllegalArgumentException.class,
                () -> PlanningRules.requireReason("r".repeat(1001)));
    }

    @Test
    void schedulesMustNotStartInThePast() {
        assertThrows(IllegalArgumentException.class,
                () -> PlanningRules.requireFutureStart(start, start.plusMinutes(1)));
        PlanningRules.requireFutureStart(start, start.minusMinutes(1));
    }
}
