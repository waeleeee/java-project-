package service;

import enums.Priority;
import java.time.LocalDateTime;

public final class SlaPolicy {
    private SlaPolicy() {
    }

    public static int defaultHours(Priority priority) {
        return switch (priority) {
            case CRITICAL -> 4;
            case HIGH -> 24;
            case MEDIUM -> 72;
            case LOW -> 168;
        };
    }

    public static LocalDateTime dueAt(LocalDateTime createdAt, int slaHours) {
        if (createdAt == null) {
            throw new IllegalArgumentException("Request creation time is required");
        }
        if (slaHours < 1 || slaHours > 8760) {
            throw new IllegalArgumentException("SLA values must be between 1 and 8760 hours");
        }
        return createdAt.plusHours(slaHours);
    }
}
