package knowledge;

import org.apache.commons.math3.distribution.BetaDistribution;

/**
 * How reliable a solution is, calculated from counted outcomes (never typed in and never stored).
 *
 * <p>The three possible outcomes follow a Dirichlet distribution. With counts n, prior weight W and starting values a,
 * the estimate of outcome k is (n_k + W * a_k) / (N + W); the three estimates always add up to 1. Uncertainty is not a
 * fourth outcome: it is the width of the posterior distribution, shown as the 95% credible interval of full success,
 * whose marginal distribution is Beta(n_full + W * a_full, N - n_full + W * (1 - a_full)).
 *
 * <p>In Subjective Logic terms the same numbers read: belief = n_k / (N + W), uncertainty mass = W / (N + W),
 * estimate = belief + a_k * uncertainty mass.
 */
public final class Reliability {
    /** Weight of the starting value, expressed as a number of repairs. A design choice, not a law. */
    public static final double PRIOR_WEIGHT = 2;
    public static final double NEUTRAL_START = 0.5;
    private static final double TAIL = 0.025;

    private final double full;
    private final double partial;
    private final double failed;
    private final double start;
    private final double low;
    private final double high;

    private Reliability(double full, double partial, double failed, double start) {
        this.full = full;
        this.partial = partial;
        this.failed = failed;
        this.start = start;
        double alpha = full + PRIOR_WEIGHT * start;
        BetaDistribution posterior = new BetaDistribution(null, alpha, total() + PRIOR_WEIGHT - alpha);
        this.low = posterior.inverseCumulativeProbability(TAIL);
        this.high = posterior.inverseCumulativeProbability(1 - TAIL);
    }

    /**
     * @param full    repairs that fully solved the problem through the observation period (may be age-weighted)
     * @param partial repairs that only improved it
     * @param failed  repairs that failed or whose problem returned during the observation period
     * @param start   starting value of full success: 0.5 when neutral, moved only by expert opinions
     */
    public static Reliability of(double full, double partial, double failed, double start) {
        if (full < 0 || partial < 0 || failed < 0) {
            throw new IllegalArgumentException("Outcome counts cannot be negative");
        }
        if (start <= 0 || start >= 1) {
            throw new IllegalArgumentException("The starting value must be between 0 and 1");
        }
        return new Reliability(full, partial, failed, start);
    }

    private double total() {
        return full + partial + failed;
    }

    public double getFullEstimate() {
        return (full + PRIOR_WEIGHT * start) / (total() + PRIOR_WEIGHT);
    }

    public double getPartialEstimate() {
        return (partial + PRIOR_WEIGHT * (1 - start) / 2) / (total() + PRIOR_WEIGHT);
    }

    public double getFailedEstimate() {
        return (failed + PRIOR_WEIGHT * (1 - start) / 2) / (total() + PRIOR_WEIGHT);
    }

    public double getLow() { return low; }
    public double getHigh() { return high; }
    public double getStart() { return start; }

    public long getFullPercent() { return Math.round(100 * getFullEstimate()); }
    public long getPartialPercent() { return Math.round(100 * getPartialEstimate()); }
    public long getFailedPercent() { return Math.round(100 * getFailedEstimate()); }
    public long getHelpsPercent() { return Math.round(100 * (getFullEstimate() + getPartialEstimate())); }
    public long getLowPercent() { return Math.round(100 * low); }
    public long getHighPercent() { return Math.round(100 * high); }
    public long getStartPercent() { return Math.round(100 * start); }

    /** Full successes and failures both occur often enough that the results disagree, rather than being scarce. */
    public boolean isConflicting() {
        return full >= 2 && failed >= 2 && Math.min(full, failed) / (full + failed) >= 0.3;
    }

    /** Plain-language reading of the evidence, based on the width of the credible interval; 1 or 2 results never suffice. */
    public String getEvidenceLabel() {
        if (total() == 0) {
            return "No results yet";
        }
        if (isConflicting()) {
            return "Conflicting results";
        }
        double width = high - low;
        if (total() < 3) {
            return "Little evidence";
        }
        return width > 0.6 ? "Little evidence" : width > 0.35 ? "Some evidence" : "Strong evidence";
    }

    /** CSS suffix matching {@link #getEvidenceLabel()}. */
    public String getEvidenceCode() {
        return getEvidenceLabel().split(" ")[0].toLowerCase(java.util.Locale.ROOT);
    }
}
