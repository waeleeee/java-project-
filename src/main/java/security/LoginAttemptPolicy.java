package security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;

public final class LoginAttemptPolicy {
    public static final int MAX_FAILURES = 5;
    public static final Duration FAILURE_WINDOW = Duration.ofMinutes(15);
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    public record State(int failures, LocalDateTime windowStartedAt, LocalDateTime lockedUntil) {
    }

    private LoginAttemptPolicy() {
    }

    public static String usernameKey(String username) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(username.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    public static State afterFailure(State current, LocalDateTime now) {
        if (current.lockedUntil() != null && current.lockedUntil().isAfter(now)) {
            return current;
        }
        if (!now.isBefore(current.windowStartedAt().plus(FAILURE_WINDOW))) {
            return new State(1, now, null);
        }
        int failures = current.failures() + 1;
        LocalDateTime lockedUntil = failures >= MAX_FAILURES ? now.plus(LOCK_DURATION) : null;
        return new State(failures, current.windowStartedAt(), lockedUntil);
    }
}
