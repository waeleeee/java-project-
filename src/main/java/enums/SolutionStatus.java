package enums;

/** Only published solutions are suggested; retired ones keep their evidence. */
public enum SolutionStatus {
    DRAFT("Draft"),
    PUBLISHED("Published"),
    RETIRED("Retired");

    private final String label;

    SolutionStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
