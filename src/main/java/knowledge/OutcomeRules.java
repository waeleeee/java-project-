package knowledge;

import enums.ImmediateResult;
import enums.Outcome;
import enums.RecurrenceAssessment;
import java.time.LocalDate;

/**
 * When a repair result becomes evidence. A completed intervention never counts as a success by itself.
 * The same rules are enforced by database triggers (V11) in case a write bypasses the services.
 */
public final class OutcomeRules {
    private OutcomeRules() {
    }

    /** What the technician's own check can establish: a fix that did not (fully) work, but never a full success. */
    public static Outcome establishedByTechnician(ImmediateResult result) {
        return switch (result) {
            case NONE -> Outcome.FAILED;
            case PARTIAL -> Outcome.PARTIAL_SUCCESS;
            case FULL, UNSURE -> null;
        };
    }

    public static boolean awaitsConfirmation(ImmediateResult result) {
        return establishedByTechnician(result) == null;
    }

    /** A full success needs somebody else's observation, made once the observation period is over. */
    public static void requireSupportForFullSuccess(Long performerId, Long supporterId, LocalDate observationEndsOn,
                                                    LocalDate observedOn) {
        if (performerId.equals(supporterId)) {
            throw new IllegalArgumentException("Somebody other than the technician who did the repair must confirm it");
        }
        if (observationEndsOn == null || observedOn.isBefore(observationEndsOn)) {
            throw new IllegalArgumentException("The repair can be confirmed once its observation period is over"
                    + (observationEndsOn == null ? "" : " (" + observationEndsOn + ")"));
        }
    }

    /**
     * Outcome produced by ruling on a reported recurrence, or null when the current state must not change.
     *
     * @param withinPeriod the problem came back on or before the last day of the observation period
     * @param periodOver   the observation period is over today
     * @param current      outcome of the current decision, or null
     */
    public static Outcome afterRuling(RecurrenceAssessment assessment, boolean withinPeriod, boolean periodOver,
                                      ImmediateResult immediate, Outcome current) {
        return switch (assessment) {
            // After the period, a return only feeds the recurrence statistics: the success that lasted still stands.
            case SAME_FAULT -> withinPeriod && current != Outcome.PROBLEM_RETURNED ? Outcome.PROBLEM_RETURNED : null;
            case DIFFERENT_FAULT -> periodOver && current == null && awaitsConfirmation(immediate)
                    ? Outcome.FULL_SUCCESS : null;
            case UNCLEAR -> withinPeriod && current == null ? Outcome.INCONCLUSIVE : null;
            case PENDING -> throw new IllegalArgumentException("Choose same fault, different fault or cannot tell");
        };
    }
}
