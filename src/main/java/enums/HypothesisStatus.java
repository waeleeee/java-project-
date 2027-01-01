package enums;

/** A suspected cause stays a hypothesis until a check confirms it or rules it out. */
public enum HypothesisStatus {
    SUSPECTED("Suspected"),
    RULED_OUT("Ruled out"),
    CONFIRMED("Confirmed");

    private final String label;

    HypothesisStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
