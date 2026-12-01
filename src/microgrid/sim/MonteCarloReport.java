package microgrid.sim;

import microgrid.core.Json;

/**
 * Result of a Monte Carlo study: the smart controller, the baseline controller and
 * how much better the smart one is (positive numbers = smart is better).
 */
public record MonteCarloReport(ScenarioSettings settings, SystemDesign design, String smartName, ControllerSummary smart,
                               String baselineName, ControllerSummary baseline, long elapsedMs) {

    public double costRsSaved()                { return baseline.costRsMean() - smart.costRsMean(); }
    public double unservedKwhAvoided()         { return baseline.unservedKwhMean() - smart.unservedKwhMean(); }
    public double criticalOutageHoursAvoided() { return baseline.criticalOutageHoursMean() - smart.criticalOutageHoursMean(); }
    public double co2KgAvoided()               { return baseline.co2KgMean() - smart.co2KgMean(); }
    public double dieselHoursAvoided()         { return baseline.dieselHoursMean() - smart.dieselHoursMean(); }
    public double dieselKwhAvoided()           { return baseline.dieselKwhMean() - smart.dieselKwhMean(); }

    public String toJson() {
        String improvement = "{"
                + Json.field("costRsSaved", costRsSaved()) + ","
                + Json.field("unservedKwhAvoided", unservedKwhAvoided()) + ","
                + Json.field("criticalOutageHoursAvoided", criticalOutageHoursAvoided()) + ","
                + Json.field("co2KgAvoided", co2KgAvoided()) + ","
                + Json.field("dieselHoursAvoided", dieselHoursAvoided())
                + "}";
        return "{"
                + Json.field("runs", settings.runs()) + ","
                + Json.field("days", settings.days()) + ","
                + Json.field("elapsedMs", (int) elapsedMs) + ","
                + "\"design\":{" + design.sizeFields() + "},"
                + "\"controllers\":{" + Json.field("smart", smartName) + "," + Json.field("baseline", baselineName) + "},"
                + "\"smart\":" + smart.toJson() + ","
                + "\"baseline\":" + baseline.toJson() + ","
                + "\"improvement\":" + improvement
                + "}";
    }
}
