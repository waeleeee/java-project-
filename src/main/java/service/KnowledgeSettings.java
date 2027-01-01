package service;

/**
 * Tunable choices of the knowledge model. They are design choices to evaluate, not scientific constants.
 *
 * @param minimumCases         confirmed cases needed before causes are ranked
 * @param expertSupportPercent starting value when experts support a solution (opposition mirrors it, 50 is neutral)
 * @param halfLifeMonths       age at which a result counts half; 0 keeps every result at full weight
 */
public record KnowledgeSettings(int minimumCases, int expertSupportPercent, int halfLifeMonths) {
    public static final KnowledgeSettings DEFAULTS = new KnowledgeSettings(10, 80, 0);

    public KnowledgeSettings {
        if (minimumCases < 1 || minimumCases > 1000) {
            throw new IllegalArgumentException("The minimum number of cases must be between 1 and 1000");
        }
        if (expertSupportPercent < 50 || expertSupportPercent > 95) {
            throw new IllegalArgumentException("The expert starting value must be between 50 and 95 percent");
        }
        if (halfLifeMonths < 0 || halfLifeMonths > 240) {
            throw new IllegalArgumentException("The half-life must be between 0 and 240 months");
        }
    }

    public int getMinimumCases() { return minimumCases; }
    public int getExpertSupportPercent() { return expertSupportPercent; }
    public int getHalfLifeMonths() { return halfLifeMonths; }
}
