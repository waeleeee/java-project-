package util;

import enums.RequestStatus;
import java.util.EnumSet;
import java.util.Set;

import static enums.RequestStatus.*;

/** Allowed status transitions of a maintenance request (single source of truth). */
public final class RequestWorkflow {
    private RequestWorkflow() {
    }

    public static Set<RequestStatus> next(RequestStatus from) {
        switch (from) {
            case NEW:
                return EnumSet.of(PENDING, APPROVED, REJECTED, CANCELLED);
            case PENDING:
                return EnumSet.of(APPROVED, REJECTED, CANCELLED);
            case APPROVED:
                return EnumSet.of(ASSIGNED, CANCELLED);
            case ASSIGNED:
                return EnumSet.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS:
                return EnumSet.of(COMPLETED);
            default:
                return EnumSet.noneOf(RequestStatus.class);
        }
    }

    public static boolean canTransition(RequestStatus from, RequestStatus to) {
        return next(from).contains(to);
    }

    public static boolean isFinal(RequestStatus s) {
        return next(s).isEmpty();
    }

    public static void require(RequestStatus from, RequestStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalArgumentException("Cannot change status from " + from + " to " + to);
        }
    }
}
