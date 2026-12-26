package security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class LoginAttemptPolicyTest {
    @Test
    void fifthFailureWithinWindowStartsFifteenMinuteLock() {
        LocalDateTime start = LocalDateTime.of(2026, 1, 1, 10, 0);
        LoginAttemptPolicy.State current = new LoginAttemptPolicy.State(4, start, null);

        LoginAttemptPolicy.State locked = LoginAttemptPolicy.afterFailure(current, start.plusMinutes(14));

        assertEquals(5, locked.failures());
        assertEquals(start.plusMinutes(29), locked.lockedUntil());
    }

    @Test
    void failureAfterWindowExpiresStartsANewWindowAndLockDoesNotAccumulateAttempts() {
        LocalDateTime start = LocalDateTime.of(2026, 1, 1, 10, 0);
        LoginAttemptPolicy.State expiredWindow = new LoginAttemptPolicy.State(4, start, null);
        LoginAttemptPolicy.State locked = new LoginAttemptPolicy.State(5, start, start.plusMinutes(15));

        LoginAttemptPolicy.State restarted = LoginAttemptPolicy.afterFailure(expiredWindow, start.plusMinutes(15));

        assertEquals(1, restarted.failures());
        assertNull(restarted.lockedUntil());
        assertSame(locked, LoginAttemptPolicy.afterFailure(locked, start.plusMinutes(10)));
    }

    @Test
    void usernameAttemptKeyIsCaseInsensitiveAndDoesNotStoreTheUsername() {
        String key = LoginAttemptPolicy.usernameKey("technician");

        assertEquals(key, LoginAttemptPolicy.usernameKey("TECHNICIAN"));
        assertNotEquals("technician", key);
    }
}
