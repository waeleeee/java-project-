package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import entity.Equipment;
import entity.Intervention;
import entity.MaintenanceHistory;
import entity.MaintenanceRequest;
import enums.EquipmentStatus;
import entity.User;
import jakarta.persistence.Version;
import org.junit.jupiter.api.Test;

class InterventionPhase1Test {
    @Test
    void completionKeepsEquipmentOutOfServiceOrUnderMaintenanceWhenNeeded() {
        assertEquals(EquipmentStatus.OUT_OF_SERVICE,
                InterventionService.equipmentStatusAfterCompletion(EquipmentStatus.OUT_OF_SERVICE, false));
        assertEquals(EquipmentStatus.UNDER_MAINTENANCE,
                InterventionService.equipmentStatusAfterCompletion(EquipmentStatus.UNDER_MAINTENANCE, true));
        assertEquals(EquipmentStatus.OPERATIONAL,
                InterventionService.equipmentStatusAfterCompletion(EquipmentStatus.UNDER_MAINTENANCE, false));
    }

    @Test
    void requestAndInterventionUseOptimisticVersions() throws ReflectiveOperationException {
        assertNotNull(MaintenanceRequest.class.getDeclaredField("version").getAnnotation(Version.class));
        assertNotNull(Intervention.class.getDeclaredField("version").getAnnotation(Version.class));
    }

    @Test
    void interventionHistoryRecordsRetainTheirInterventionReference() {
        Equipment equipment = new Equipment();
        MaintenanceRequest request = new MaintenanceRequest();
        request.setEquipment(equipment);
        Intervention intervention = new Intervention();
        intervention.setMaintenanceRequest(request);

        MaintenanceHistory history = InterventionService.historyFor(intervention, "Intervention completed", "Fixed", 9L);

        assertEquals(intervention, history.getIntervention());
    }

    @Test
    void rescheduleAuditPreservesThePreviousTechniciansRecordedWork() {
        User oldTechnician = new User();
        oldTechnician.setFirstName("Old");
        oldTechnician.setLastName("Technician");
        User newTechnician = new User();
        newTechnician.setFirstName("New");
        newTechnician.setLastName("Technician");
        User manager = new User();
        manager.setFirstName("Shift");
        manager.setLastName("Manager");

        String details = InterventionService.scheduleChangeDetails(oldTechnician, newTechnician,
                java.time.LocalDateTime.of(2026, 12, 27, 9, 0),
                java.time.LocalDateTime.of(2026, 12, 27, 11, 0), 120,
                java.time.LocalDateTime.of(2026, 12, 27, 12, 0),
                java.time.LocalDateTime.of(2026, 12, 27, 14, 0), 120,
                "Shift coverage", manager, "Replaced the motor", "Inspected wiring");

        org.junit.jupiter.api.Assertions.assertTrue(details.contains("Shift coverage"));
        org.junit.jupiter.api.Assertions.assertTrue(details.contains("Previous technician's recorded work: Replaced the motor"));
        org.junit.jupiter.api.Assertions.assertTrue(details.contains("Previous work notes: Inspected wiring"));
        org.junit.jupiter.api.Assertions.assertTrue(details.contains("Old Technician -> New Technician"));
    }
}
