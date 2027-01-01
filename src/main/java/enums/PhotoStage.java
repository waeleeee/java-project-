package enums;

/** When a photo was taken during an intervention. */
public enum PhotoStage {
    BEFORE("Before"),
    DURING("During"),
    AFTER("After");

    private final String label;

    PhotoStage(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
