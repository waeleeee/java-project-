package enums;

/** What a user is allowed to do. */
public enum RoleName {
    ADMIN("Administrator"),
    MANAGER("Manager"),
    TECHNICIAN("Technician"),
    EMPLOYEE("Employee");

    private final String label;

    RoleName(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
