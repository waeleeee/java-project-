package enums;

/** Who or what supports a lasting success. */
public enum FeedbackType {
    EMPLOYEE_CONFIRMATION("Requester confirmation"),
    OBJECTIVE_CHECK("Objective check");

    private final String label;

    FeedbackType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
