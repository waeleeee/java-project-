package util;

import jakarta.persistence.OptimisticLockException;
import org.hibernate.StaleObjectStateException;
import org.hibernate.exception.ConstraintViolationException;

public final class PersistenceConflict {
    public static final String ACTIVE_INTERVENTION_CONSTRAINT = "uq_interventions_one_active_per_request";
    private static final String STALE_RECORD_MESSAGE =
            "This record changed while you were working. Reload the latest version and try again.";
    private static final String ACTIVE_INTERVENTION_MESSAGE =
            "This request already has an active intervention. Refresh and resolve the current assignment before retrying.";

    private PersistenceConflict() {
    }

    public static ConflictException asConflict(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof OptimisticLockException || cause instanceof StaleObjectStateException) {
                return new ConflictException(STALE_RECORD_MESSAGE);
            }
            if (cause instanceof ConstraintViolationException violation
                    && ACTIVE_INTERVENTION_CONSTRAINT.equals(violation.getConstraintName())) {
                return new ConflictException(ACTIVE_INTERVENTION_MESSAGE);
            }
            if (cause.getCause() == cause) {
                break;
            }
        }
        return null;
    }
}
