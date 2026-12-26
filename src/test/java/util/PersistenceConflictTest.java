package util;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.OptimisticLockException;
import java.sql.SQLException;
import org.hibernate.StaleObjectStateException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;

class PersistenceConflictTest {
    @Test
    void turnsOptimisticLockFailuresIntoARefreshAndRetryMessage() {
        ConflictException conflict = PersistenceConflict.asConflict(
                new jakarta.persistence.RollbackException("commit failed", new OptimisticLockException()));

        assertNotNull(conflict);
        assertTrue(conflict.getMessage().contains("Reload"));
        assertNotNull(PersistenceConflict.asConflict(new StaleObjectStateException("Intervention", 12L)));
    }

    @Test
    void recognizesOnlyTheActiveInterventionUniquenessConflict() {
        ConstraintViolationException duplicate = new ConstraintViolationException("duplicate", new SQLException(),
                PersistenceConflict.ACTIVE_INTERVENTION_CONSTRAINT);
        ConstraintViolationException unrelated = new ConstraintViolationException("duplicate", new SQLException(),
                "users_username_key");

        assertNotNull(PersistenceConflict.asConflict(duplicate));
        assertTrue(PersistenceConflict.asConflict(duplicate).getMessage().contains("active intervention"));
        assertNull(PersistenceConflict.asConflict(unrelated));
    }
}
