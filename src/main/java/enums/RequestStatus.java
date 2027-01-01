package enums;

/** Life of a maintenance request and of its interventions. */
public enum RequestStatus {
    NEW("New"),
    PENDING("On hold"),
    APPROVED("Approved"),
    ASSIGNED("Assigned"),
    IN_PROGRESS("In progress"),
    COMPLETED("Completed"),
    REJECTED("Rejected"),
    CANCELLED("Cancelled");

    private final String label;

    RequestStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
