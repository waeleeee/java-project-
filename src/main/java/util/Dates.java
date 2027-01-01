package util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** Small date helpers used by entities (JSP-friendly text getters). */
public final class Dates {
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter LOCAL_INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_AND_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private Dates() {
    }

    /** "Today, 14:30", "Yesterday, 09:00", "Mon 4 Jan, 08:00"; the year appears when it is not the current one. */
    public static String friendly(LocalDateTime value, LocalDateTime now) {
        if (value == null) {
            return "";
        }
        long days = ChronoUnit.DAYS.between(now.toLocalDate(), value.toLocalDate());
        String day = days == 0 ? "Today" : days == 1 ? "Tomorrow" : days == -1 ? "Yesterday"
                : (value.getYear() == now.getYear() ? DAY : DAY_AND_YEAR).format(value);
        return day + ", " + TIME.format(value);
    }

    /** 45 -> "45 min", 120 -> "2 h", 150 -> "2 h 30 min". */
    public static String duration(int minutes) {
        int hours = minutes / 60;
        int rest = minutes % 60;
        return hours == 0 ? rest + " min" : rest == 0 ? hours + " h" : hours + " h " + rest + " min";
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
