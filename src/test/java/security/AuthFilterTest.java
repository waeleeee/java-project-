package security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.User;
import enums.RoleName;
import jakarta.servlet.http.HttpSession;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AuthFilterTest {
    @Test
    void refreshesTheSessionRoleFromTheCurrentEnabledUser() {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(AccessPolicy.ROLE, RoleName.ADMIN.name());
        HttpSession session = session(attributes);
        User current = new User("worker", "worker@example.com", "hash", "Work", "User", RoleName.EMPLOYEE);

        assertTrue(AuthFilter.refreshAuthenticatedSession(session, current));
        assertEquals(RoleName.EMPLOYEE.name(), attributes.get(AccessPolicy.ROLE));
        assertEquals("worker", attributes.get("username"));
    }

    @Test
    void invalidatesASessionWhenTheCurrentUserIsDisabled() {
        Map<String, Object> attributes = new HashMap<>();
        HttpSession session = session(attributes);
        User current = new User("worker", "worker@example.com", "hash", "Work", "User", RoleName.EMPLOYEE);
        current.setEnabled(false);

        assertFalse(AuthFilter.refreshAuthenticatedSession(session, current));
        assertTrue((Boolean) attributes.get("invalidated"));
    }

    @Test
    void invalidatesASessionOpenedBeforeThePasswordChanged() {
        Map<String, Object> attributes = new HashMap<>();
        HttpSession session = session(attributes);
        User current = new User("worker", "worker@example.com", "old-hash", "Work", "User", RoleName.EMPLOYEE);
        SecurityService.startSession(session, current);
        assertTrue(AuthFilter.refreshAuthenticatedSession(session, current));

        current.setPassword("new-hash");
        assertFalse(AuthFilter.refreshAuthenticatedSession(session, current));
        assertTrue((Boolean) attributes.get("invalidated"));
    }

    private static HttpSession session(Map<String, Object> attributes) {
        return (HttpSession) Proxy.newProxyInstance(AuthFilterTest.class.getClassLoader(),
                new Class<?>[] {HttpSession.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "setAttribute" -> attributes.put((String) args[0], args[1]);
                        case "getAttribute" -> {
                            return attributes.get((String) args[0]);
                        }
                        case "invalidate" -> attributes.put("invalidated", true);
                        default -> {
                            return null;
                        }
                    }
                    return null;
                });
    }
}
