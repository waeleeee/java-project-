package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import enums.Priority;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class SlaPolicyTest {
    @Test
    void defaultsMatchTheConfiguredCalendarTimeTargets() {
        assertEquals(4, SlaPolicy.defaultHours(Priority.CRITICAL));
        assertEquals(24, SlaPolicy.defaultHours(Priority.HIGH));
        assertEquals(72, SlaPolicy.defaultHours(Priority.MEDIUM));
        assertEquals(168, SlaPolicy.defaultHours(Priority.LOW));
    }

    @Test
    void dueDateIsCalculatedFromCreationTimeForTheSelectedPriorityTarget() {
        LocalDateTime created = LocalDateTime.of(2026, 12, 26, 12, 30);
        assertEquals(created.plusHours(4), SlaPolicy.dueAt(created, SlaPolicy.defaultHours(Priority.CRITICAL)));
        assertEquals(created.plusHours(168), SlaPolicy.dueAt(created, SlaPolicy.defaultHours(Priority.LOW)));
    }

    @Test
    void invalidConfiguredHoursAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> SlaPolicy.dueAt(LocalDateTime.now(), 0));
        assertThrows(IllegalArgumentException.class, () -> SlaPolicy.dueAt(LocalDateTime.now(), 8761));
    }
}
