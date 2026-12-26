package entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NotificationTest {
    @Test
    void acceptsInternalRequestAndInterventionTargets() {
        Notification request = new Notification(null, "Request", "Details", "/requests/view?id=12");
        Notification intervention = new Notification(null, "Intervention", "Details", "/interventions/view?id=7");

        assertEquals("/requests/view?id=12", request.getTargetPath());
        assertEquals("/interventions/view?id=7", intervention.getTargetPath());
    }

    @Test
    void rejectsExternalNotificationTargets() {
        Notification notification = new Notification(null, "Request", "Details");

        assertThrows(IllegalArgumentException.class,
                () -> notification.setTargetPath("https://example.com/requests/view?id=12"));
        assertNull(notification.getTargetPath());
    }
}
