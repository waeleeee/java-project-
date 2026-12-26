package security;

import enums.RoleName;
import jakarta.servlet.http.HttpSession;
import util.AccessDeniedException;

/** Server-side role checks used by every controller. */
public final class AccessPolicy {
    public static final String USER_ID = "userId";
    public static final String ROLE = "roleName";

    private AccessPolicy() {
    }

    public static boolean isLoggedIn(HttpSession s) {
        return s != null && s.getAttribute(USER_ID) != null && s.getAttribute(ROLE) != null;
    }

    public static Long userId(HttpSession s) {
        if (!isLoggedIn(s)) {
            throw new AccessDeniedException("Not authenticated");
        }
        return (Long) s.getAttribute(USER_ID);
    }

    public static RoleName role(HttpSession s) {
        if (!isLoggedIn(s)) {
            throw new AccessDeniedException("Not authenticated");
        }
        return RoleName.valueOf((String) s.getAttribute(ROLE));
    }

    public static boolean hasAnyRole(RoleName actual, RoleName... allowed) {
        for (RoleName r : allowed) {
            if (r == actual) {
                return true;
            }
        }
        return false;
    }

    /** Throws AccessDeniedException unless the session user has one of the allowed roles. */
    public static void require(HttpSession s, RoleName... allowed) {
        if (!hasAnyRole(role(s), allowed)) {
            throw new AccessDeniedException("You do not have permission to perform this action");
        }
    }

    public static boolean isStaff(RoleName r) {
        return r == RoleName.ADMIN || r == RoleName.MANAGER;
    }
}
