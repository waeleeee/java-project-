package enums;

/** Whether a problem that came back is the fault that was repaired. */
public enum RecurrenceAssessment {
    PENDING("Waiting for a ruling"),
    SAME_FAULT("Same fault"),
    DIFFERENT_FAULT("Different fault"),
    UNCLEAR("Cannot tell");

    private final String label;

    RecurrenceAssessment(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
