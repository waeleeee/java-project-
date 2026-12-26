package util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Small date helpers used by entities (JSP-friendly text getters). */
public final class Dates {
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter LOCAL_INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private Dates() {
    }

    public static String format(LocalDateTime value) {
        return value == null ? "" : DISPLAY.format(value);
    }

    public static String formatLocalInput(LocalDateTime value) {
        return value == null ? "" : LOCAL_INPUT.format(value);
    }

    /** Parses an HTML datetime-local value ("2026-12-20T09:30"); blank returns null. */
    public static LocalDateTime parseLocal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim());
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date/time format");
        }
    }
}
