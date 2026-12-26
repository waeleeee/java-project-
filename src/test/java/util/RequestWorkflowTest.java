package util;

import static org.junit.jupiter.api.Assertions.*;

import enums.RequestStatus;
import org.junit.jupiter.api.Test;

class RequestWorkflowTest {
    @Test
    void happyPathIsAllowed() {
        assertTrue(RequestWorkflow.canTransition(RequestStatus.NEW, RequestStatus.APPROVED));
        assertTrue(RequestWorkflow.canTransition(RequestStatus.APPROVED, RequestStatus.ASSIGNED));
        assertTrue(RequestWorkflow.canTransition(RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS));
        assertTrue(RequestWorkflow.canTransition(RequestStatus.IN_PROGRESS, RequestStatus.COMPLETED));
    }

    @Test
    void skippingStepsIsRejected() {
        assertFalse(RequestWorkflow.canTransition(RequestStatus.NEW, RequestStatus.COMPLETED));
        assertFalse(RequestWorkflow.canTransition(RequestStatus.APPROVED, RequestStatus.IN_PROGRESS));
        assertThrows(IllegalArgumentException.class, () -> RequestWorkflow.require(RequestStatus.NEW, RequestStatus.IN_PROGRESS));
    }

    @Test
    void finalStatesHaveNoExit() {
        for (RequestStatus s : new RequestStatus[] {RequestStatus.COMPLETED, RequestStatus.REJECTED, RequestStatus.CANCELLED}) {
            assertTrue(RequestWorkflow.isFinal(s), s + " must be final");
        }
        assertFalse(RequestWorkflow.isFinal(RequestStatus.IN_PROGRESS));
    }

    @Test
    void inProgressCannotBeCancelled() {
        assertFalse(RequestWorkflow.canTransition(RequestStatus.IN_PROGRESS, RequestStatus.CANCELLED));
    }
}
