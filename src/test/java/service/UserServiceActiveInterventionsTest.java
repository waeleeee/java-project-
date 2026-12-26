package service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Intervention;
import entity.MaintenanceRequest;
import enums.RequestStatus;
import java.util.List;
import org.junit.jupiter.api.Test;

class UserServiceActiveInterventionsTest {
    @Test
    void refusesRoleOrDeactivationChangeAndNamesInterventionsThatNeedReassignment() {
        MaintenanceRequest request = new MaintenanceRequest();
        request.setTitle("Boiler leak");
        Intervention assigned = new Intervention();
        assigned.setId(41L);
        assigned.setMaintenanceRequest(request);
        assigned.setStatus(RequestStatus.ASSIGNED);
        Intervention inProgress = new Intervention();
        inProgress.setId(42L);
        inProgress.setMaintenanceRequest(request);
        inProgress.setStatus(RequestStatus.IN_PROGRESS);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> UserService.requireNoActiveInterventions(List.of(assigned, inProgress)));

        assertTrue(error.getMessage().contains("#41"));
        assertTrue(error.getMessage().contains("#42"));
        assertTrue(error.getMessage().contains("Boiler leak"));
        assertTrue(error.getMessage().contains("Reassign"));
    }

    @Test
    void allowsRoleOrDeactivationChangeWhenNoActiveWorkExists() {
        assertDoesNotThrow(() -> UserService.requireNoActiveInterventions(List.of()));
    }
}
