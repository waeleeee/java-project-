package service;

import enums.Priority;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public record ReportFilter(LocalDate fromDate, LocalDate toDate, Long equipmentId,
                           String location, Long technicianId, Priority priority) {
    public ReportFilter {
        if (fromDate == null || toDate == null || fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("Select a valid report date range");
        }
        if (location != null && location.isBlank()) {
            location = null;
        }
    }

    public LocalDate getFromDate() {
        return fromDate;
    }

    public LocalDate getToDate() {
        return toDate;
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public String getLocation() {
        return location;
    }

    public Long getTechnicianId() {
        return technicianId;
    }

    public Priority getPriority() {
        return priority;
    }

    public LocalDateTime startAt() {
        return fromDate.atStartOfDay();
    }

    public LocalDateTime untilAt() {
        return toDate.plusDays(1).atStartOfDay();
    }

    public long periodDays() {
        return ChronoUnit.DAYS.between(fromDate, toDate) + 1;
    }

    public ReportFilter previousPeriod() {
        long days = periodDays();
        return new ReportFilter(fromDate.minusDays(days), toDate.minusDays(days),
                equipmentId, location, technicianId, priority);
    }
}
