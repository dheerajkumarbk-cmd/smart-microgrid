package microgrid.sim;

import microgrid.core.Json;

/**
 * The score of one design after a short Monte Carlo (an immutable value object).
 * Money and hours are PER YEAR.
 *
 * @param costRsPerYear yearly cost in real money: equipment share + diesel + battery wear
 * @param fitness       what the optimiser minimises: cost + penalties for power cuts
 */
public record Evaluation(SystemDesign design, double capexRsPerYear, double opexRsPerYear,
                         double costRsPerYear, double lolpPct, double unservedKwhPerYear,
                         double criticalOutageHoursPerYear, double fitness) {

    public String toJson() {
        return "{"
                + design.sizeFields() + ","
                + Json.field("costRsPerYear", costRsPerYear) + ","
                + Json.field("capexRsPerYear", capexRsPerYear) + ","
                + Json.field("opexRsPerYear", opexRsPerYear) + ","
                + Json.field("lolpPct", lolpPct) + ","
                + Json.field("unservedKwhPerYear", unservedKwhPerYear) + ","
                + Json.field("criticalOutageHours", criticalOutageHoursPerYear) + ","
                + Json.field("fitness", fitness)
                + "}";
    }
}
