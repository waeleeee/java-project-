package knowledge;

import java.util.List;

/** Result of the yes/no model of one cause, with everything needed to explain it. */
public final class CauseScore {
    /** How much one checked symptom moved the score: above 0 it speaks for the cause, below 0 against it. */
    public record Contribution(Long symptomId, boolean present, double weight) {
    }

    private final Long causeId;
    private final double probability;
    private final int casesWithCause;
    private final int cases;
    private final List<Contribution> contributions;

    CauseScore(Long causeId, double probability, int casesWithCause, int cases, List<Contribution> contributions) {
        this.causeId = causeId;
        this.probability = probability;
        this.casesWithCause = casesWithCause;
        this.cases = cases;
        this.contributions = List.copyOf(contributions);
    }

    public Long getCauseId() { return causeId; }
    public double getProbability() { return probability; }
    public int getCasesWithCause() { return casesWithCause; }
    public int getCases() { return cases; }
    public List<Contribution> getContributions() { return contributions; }
    public long getPercent() { return Math.round(100 * probability); }

    /** Shown instead of the number: the score is a model estimate, not a measured frequency. */
    public String getBand() {
        return probability >= 0.6 ? "Likely" : probability >= 0.25 ? "Possible" : "Unlikely";
    }
}
