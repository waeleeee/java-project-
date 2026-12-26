package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import entity.Equipment;
import entity.Intervention;
import entity.MaintenanceHistory;
import entity.MaintenanceRequest;
import enums.EquipmentStatus;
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
}
