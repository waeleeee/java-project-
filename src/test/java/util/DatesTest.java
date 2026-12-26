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
}
