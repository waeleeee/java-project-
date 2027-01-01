package security;

import entity.User;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.util.Base64;
import org.mindrot.jbcrypt.BCrypt;

/** Password hashing (BCrypt) and session helpers. */
public final class SecurityService {
    /** Session copy of the password hash; a password change therefore signs out every other session. */
    static final String CREDENTIAL = "credentialHash";
    private static final int BCRYPT_ROUNDS = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    private SecurityService() {
    }

    public static String hashPassword(String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Password cannot be empty");
        }
        return BCrypt.hashpw(password, BCrypt.gensalt(BCRYPT_ROUNDS));
    }

    public static boolean verifyPassword(String plaintext, String hash) {
        if (plaintext == null || hash == null) {
            return false;
        }
        try {
            return BCrypt.checkpw(plaintext, hash);
        } catch (IllegalArgumentException e) {
            return false; // malformed hash
        }
    }

    public static String newToken() {
        byte[] b = new byte[24];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    /** Stores the authenticated identity in the session (call after changeSessionId()). */
    public static void startSession(HttpSession session, User user) {
        session.setMaxInactiveInterval(30 * 60);
        session.setAttribute(AccessPolicy.USER_ID, user.getId());
        refreshSessionIdentity(session, user);
        session.setAttribute(CREDENTIAL, user.getPassword());
        session.setAttribute("csrf", newToken());
    }

    public static void refreshSessionIdentity(HttpSession session, User user) {
        session.setAttribute("username", user.getUsername());
        session.setAttribute("fullName", user.getFullName());
        session.setAttribute(AccessPolicy.ROLE, user.getRole().name());
    }
}
