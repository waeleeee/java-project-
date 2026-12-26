package service;

import java.time.LocalDateTime;

public final class PlanningRules {
    public static final int DEFAULT_DURATION_MINUTES = 120;
    public static final int MAX_DURATION_MINUTES = 10080;

    private PlanningRules() {
    }

    public static LocalDateTime plannedEnd(LocalDateTime start, int durationMinutes) {
        if (start == null) {
            throw new IllegalArgumentException("Please choose a scheduled date and time");
        }
        if (durationMinutes < 1 || durationMinutes > MAX_DURATION_MINUTES) {
            throw new IllegalArgumentException("Estimated duration must be between 1 minute and 7 days");
        }
        return start.plusMinutes(durationMinutes);
    }

    public static void requireFutureStart(LocalDateTime start, LocalDateTime now) {
        if (start == null) {
            throw new IllegalArgumentException("Please choose a scheduled date and time");
        }
        if (start.isBefore(now)) {
            throw new IllegalArgumentException("Scheduled date and time must be in the future");
        }
    }

    public static void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required for schedule changes");
        }
        if (reason.trim().length() > 1000) {
            throw new IllegalArgumentException("Reason must be 1000 characters or fewer");
        }
    }

    public static boolean overlaps(LocalDateTime firstStart, LocalDateTime firstEnd,
                                   LocalDateTime secondStart, LocalDateTime secondEnd) {
        return firstStart.isBefore(secondEnd) && secondStart.isBefore(firstEnd);
    }
}
