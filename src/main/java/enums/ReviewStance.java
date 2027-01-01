package enums;

/** An expert opinion. It moves the starting value of an estimate and is never counted as a result. */
public enum ReviewStance {
    SUPPORTS("Supports"),
    NEUTRAL("Neutral"),
    OPPOSES("Opposes");

    private final String label;

    ReviewStance(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
