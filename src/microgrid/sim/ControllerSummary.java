package microgrid.sim;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import microgrid.core.Json;

/**
 * What many random runs of ONE controller add up to (an immutable value object).
 *
 * WHY MANY RUNS GIVE A PROBABILITY: one run is just one possible future. If we play
 * hundreds of futures and count how often something happens (for example "a building
 * was dark"), that share is an estimate of its probability. The more runs, the
 * closer the estimate (the error shrinks roughly like 1 / square root of the runs).
 *
 * All "Mean" values are averages per run (one run = the chosen number of days).
 *
 * @param lolpPct LOSS OF LOAD PROBABILITY: % of all simulated hours with any unserved demand
 */
public record ControllerSummary(double lolpPct, double unservedKwhMean, double criticalOutageHoursMean,
                                double costRsMean, double costRsP5, double costRsP95, double dieselHoursMean,
                                double dieselKwhMean, double batteryKwhMean, double co2KgMean,
                                double renewableSharePct, double switchingActionsMean,
                                List<HistogramBin> costHistogram, List<BuildingOutage> perBuildingOutageHours) {

    /** Number of bars in the cost histogram. */
    public static final int BINS = 12;

    /** One bar of the cost histogram: how many runs cost between from and to. */
    public record HistogramBin(double from, double to, int count) { }

    /** Average hours per run that one building was without power. */
    public record BuildingOutage(String name, double hoursMean) { }

    public ControllerSummary {
        costHistogram = List.copyOf(costHistogram);
        perBuildingOutageHours = List.copyOf(perBuildingOutageHours);
    }

    /**
     * Aggregates the runs of one controller.
     * histogramFrom / histogramTo are shared by both controllers so their bars line up.
     */
    public static ControllerSummary of(List<RunResult> runs, List<BuildingProfile> buildings,
                                       double histogramFrom, double histogramTo) {
        int n = runs.size();
        double hours = 0, shortHours = 0, unserved = 0, critical = 0, diesel = 0, dieselKwh = 0;
        double batteryKwh = 0, co2 = 0, renewable = 0, supplied = 0, switching = 0;
        double[] costs = new double[n];
        double[] perBuilding = new double[buildings.size()];
        for (int i = 0; i < n; i++) {
            RunResult r = runs.get(i);
            hours += r.hours();
            shortHours += r.shortHours();
            unserved += r.unservedKwh();
            critical += r.criticalOutageHours();
            diesel += r.dieselHours();
            dieselKwh += r.dieselKwh();
            batteryKwh += r.batteryKwh();
            co2 += r.co2Kg();
            renewable += r.renewableKwh();
            supplied += r.suppliedKwh();
            switching += r.switchingActions();
            costs[i] = r.costRs();
            for (int b = 0; b < perBuilding.length; b++) perBuilding[b] += r.outageHoursOf(b);
        }
        Arrays.sort(costs);

        List<BuildingOutage> outages = new ArrayList<>();
        for (int b = 0; b < perBuilding.length; b++) {
            outages.add(new BuildingOutage(buildings.get(b).name(), perBuilding[b] / n));
        }
        return new ControllerSummary(100.0 * shortHours / hours, unserved / n, critical / n,
                Arrays.stream(costs).average().orElse(0), percentile(costs, 5), percentile(costs, 95),
                diesel / n, dieselKwh / n, batteryKwh / n, co2 / n,
                supplied > 0 ? 100.0 * renewable / supplied : 0, switching / n,
                histogram(costs, histogramFrom, histogramTo), outages);
    }

    /** Nearest-rank percentile of an already sorted array. */
    static double percentile(double[] sorted, double pct) {
        if (sorted.length == 0) return 0;
        int rank = (int) Math.ceil(pct / 100.0 * sorted.length);
        return sorted[Math.max(0, Math.min(sorted.length - 1, rank - 1))];
    }

    private static List<HistogramBin> histogram(double[] values, double from, double to) {
        double width = to > from ? (to - from) / BINS : 1;
        int[] counts = new int[BINS];
        for (double v : values) {
            int bin = (int) ((v - from) / width);
            counts[Math.max(0, Math.min(BINS - 1, bin))]++;
        }
        List<HistogramBin> bins = new ArrayList<>();
        for (int i = 0; i < BINS; i++) bins.add(new HistogramBin(from + i * width, from + (i + 1) * width, counts[i]));
        return bins;
    }

    public String toJson() {
        List<String> bins = new ArrayList<>();
        for (HistogramBin b : costHistogram) {
            bins.add("{" + Json.field("from", b.from()) + "," + Json.field("to", b.to()) + ","
                    + Json.field("count", b.count()) + "}");
        }
        List<String> buildings = new ArrayList<>();
        for (BuildingOutage o : perBuildingOutageHours) {
            buildings.add("{" + Json.field("name", o.name()) + "," + Json.field("hoursMean", o.hoursMean()) + "}");
        }
        return "{"
                + Json.field("lolpPct", lolpPct) + ","
                + Json.field("unservedKwhMean", unservedKwhMean) + ","
                + Json.field("criticalOutageHoursMean", criticalOutageHoursMean) + ","
                + Json.field("costRsMean", costRsMean) + ","
                + Json.field("costRsP5", costRsP5) + ","
                + Json.field("costRsP95", costRsP95) + ","
                + Json.field("dieselHoursMean", dieselHoursMean) + ","
                + Json.field("dieselKwhMean", dieselKwhMean) + ","
                + Json.field("co2KgMean", co2KgMean) + ","
                + Json.field("renewableSharePct", renewableSharePct) + ","
                + Json.field("switchingActionsMean", switchingActionsMean) + ","
                + "\"costHistogram\":" + Json.array(bins) + ","
                + "\"perBuildingOutageHours\":" + Json.array(buildings)
                + "}";
    }
}
