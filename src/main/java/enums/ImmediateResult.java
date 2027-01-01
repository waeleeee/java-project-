package enums;

/** What the technician saw right after the fix. This is not yet evidence of a lasting success. */
public enum ImmediateResult {
    FULL("Solved"),
    PARTIAL("Partly improved"),
    NONE("Not solved"),
    UNSURE("Not sure");

    private final String label;

    ImmediateResult(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
