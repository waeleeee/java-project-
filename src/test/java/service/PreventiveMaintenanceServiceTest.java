package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class PreventiveMaintenanceServiceTest {
    @Test
    void planRequiresValidFrequencyDurationAndChecklist() {
        LocalDate due = LocalDate.of(2027, 1, 10);
        assertThrows(IllegalArgumentException.class, () -> PreventiveMaintenanceService.validatePlan(
                "Monthly inspection", 0, 60, due, List.of("Inspect")));
        assertThrows(IllegalArgumentException.class, () -> PreventiveMaintenanceService.validatePlan(
                "Monthly inspection", 30, 0, due, List.of("Inspect")));
        assertThrows(IllegalArgumentException.class, () -> PreventiveMaintenanceService.validatePlan(
                "Monthly inspection", 30, 60, due, List.of()));
        assertThrows(IllegalArgumentException.class, () -> PreventiveMaintenanceService.validatePlan(
                "Monthly inspection", 30, 60, due, List.of(" ".repeat(4))));
    }

    @Test
    void generationHistoryRecordsEverySkippedDateAndTheNextFutureDate() {
        LocalDate due = LocalDate.of(2027, 1, 1);
        String details = PreventiveMaintenanceService.generationHistoryDetails(due,
                List.of(due.plusDays(7), due.plusDays(14)), due.plusDays(21));

        assertTrue(details.contains("Created one request for due date 2027-01-01"));
        assertTrue(details.contains("Skipped due dates: 2027-01-08, 2027-01-15"));
        assertTrue(details.endsWith("Next due date: 2027-01-22."));
        assertEquals(1, details.split("Created one request", -1).length - 1);
    }
}
