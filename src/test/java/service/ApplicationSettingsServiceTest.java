package service;

import enums.Priority;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class ApplicationSettingsServiceTest {
    private final ApplicationSettingsService settings = new ApplicationSettingsService();

    @Test
    void rejectsBlankOrganizationName() {
        assertThrows(IllegalArgumentException.class,
                () -> settings.update(" ", "", Priority.MEDIUM));
    }

    @Test
    void rejectsInvalidSupportEmail() {
        assertThrows(IllegalArgumentException.class,
                () -> settings.update("Workshop", "not-an-email", Priority.MEDIUM));
    }

    @Test
    void requiresDefaultPriority() {
        assertThrows(IllegalArgumentException.class,
                () -> settings.update("Workshop", "", null));
    }

    @Test
    void rejectsInvalidSlaHoursBeforeSaving() {
        assertThrows(IllegalArgumentException.class,
                () -> settings.update("Workshop", "", Priority.MEDIUM, 0, 24, 72, 168));
        assertThrows(IllegalArgumentException.class,
                () -> settings.update("Workshop", "", Priority.MEDIUM, 4, 24, 72, 8761));
    }
}
