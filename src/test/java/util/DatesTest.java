package util;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class DatesTest {
    @Test
    void formatsAndParses() {
        assertEquals("", Dates.format(null));
        assertEquals("2026-12-20 09:30", Dates.format(LocalDateTime.of(2026, 12, 20, 9, 30)));
        assertEquals(LocalDateTime.of(2026, 12, 20, 9, 30), Dates.parseLocal("2026-12-20T09:30"));
        assertNull(Dates.parseLocal(" "));
    }

    @Test
    void rejectsGarbage() {
        assertThrows(IllegalArgumentException.class, () -> Dates.parseLocal("tomorrow"));
    }

    @Test
    void formatsLocalInputWithoutUnsupportedFractionalSeconds() {
        LocalDateTime value = LocalDateTime.of(2026, 12, 27, 22, 6, 41, 368_615_000);
        assertEquals("2026-12-27T22:06:41", Dates.formatLocalInput(value));
        assertEquals(value.withNano(0), Dates.parseLocal(Dates.formatLocalInput(value)));
    }
}
