package security;

import static org.junit.jupiter.api.Assertions.*;

import enums.RoleName;
import org.junit.jupiter.api.Test;
import util.AccessDeniedException;

class SecurityServiceTest {
    @Test
    void passwordIsHashedAndVerified() {
        String hash = SecurityService.hashPassword("Secret123!");
        assertNotEquals("Secret123!", hash);
        assertTrue(hash.startsWith("$2"));
        assertTrue(SecurityService.verifyPassword("Secret123!", hash));
        assertFalse(SecurityService.verifyPassword("wrong", hash));
        assertFalse(SecurityService.verifyPassword("x", "not-a-hash"));
        assertFalse(SecurityService.verifyPassword(null, hash));
    }

    @Test
    void demoDataHashMatchesDocumentedPassword() {
        assertTrue(SecurityService.verifyPassword("Password123!",
                "$2a$10$Cw80qEP7ntEqFmNQbg6WneMHpgb/xUdDgtNCguNi3Ngt3atlOCqN."));
    }

    @Test
    void tokensAreUnique() {
        assertNotEquals(SecurityService.newToken(), SecurityService.newToken());
    }

    @Test
    void roleChecksAreExact() {
        assertTrue(AccessPolicy.hasAnyRole(RoleName.MANAGER, RoleName.ADMIN, RoleName.MANAGER));
        assertFalse(AccessPolicy.hasAnyRole(RoleName.EMPLOYEE, RoleName.ADMIN, RoleName.MANAGER));
        assertTrue(AccessPolicy.isStaff(RoleName.ADMIN));
        assertFalse(AccessPolicy.isStaff(RoleName.TECHNICIAN));
        assertThrows(AccessDeniedException.class, () -> AccessPolicy.require(null, RoleName.ADMIN));
    }
}
