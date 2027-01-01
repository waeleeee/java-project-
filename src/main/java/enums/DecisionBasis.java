package enums;

/** What an outcome decision rests on. */
public enum DecisionBasis {
    TECHNICIAN_CHECK("Technician check"),
    EMPLOYEE_CONFIRMATION("Requester confirmation"),
    OBJECTIVE_CHECK("Objective check"),
    RULING("Ruling");

    private final String label;

    DecisionBasis(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
