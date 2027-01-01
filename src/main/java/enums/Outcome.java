package enums;

/** Accepted result of a repair attempt. */
public enum Outcome {
    FULL_SUCCESS("Fully successful"),
    PARTIAL_SUCCESS("Partially successful"),
    FAILED("Failed"),
    PROBLEM_RETURNED("Problem returned"),
    INCONCLUSIVE("Inconclusive");

    private final String label;

    Outcome(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
