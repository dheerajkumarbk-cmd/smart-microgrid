package microgrid.sim;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import microgrid.core.Json;

/**
 * BUSINESS VALUE of the product: what the smart controller saves in one month
 * compared with a naive manual operator, on the village as it is right now.
 *
 * It runs a Monte Carlo (many random 30-day months) with both controllers and turns
 * the differences into litres of diesel, rupees, CO2 and hours. The answer is kept
 * for 60 seconds, because it does not change much from one minute to the next.
 * The reply always lists its assumptions, so nobody mistakes an estimate for a fact.
 */
public final class ImpactEstimator {

    private static final int DAYS = 30;
    private static final int RUNS = 200;
    private static final long SEED = 2026;
    private static final double NOISE_PCT = 8;
    private static final double FAILURE_PCT = 2;
    private static final double MINUTES_PER_DECISION = 2;
    private static final double BATTERY_WEAR_RS_PER_KWH = 1.0;   // same as the Battery class
    private static final long CACHE_MS = 60_000;

    private final MonteCarloRunner runner;
    private final Path pricesFile;

    private String cachedJson;
    private String cachedKey;
    private long cachedAt;

    public ImpactEstimator(MonteCarloRunner runner, Path pricesFile) {
        this.runner = runner;
        this.pricesFile = pricesFile;
    }

    /** The impact report as JSON (from the cache when it is fresh and the grid is unchanged). */
    public synchronized String estimate(GridModel model) {
        long now = System.currentTimeMillis();
        String key = model.signature();
        if (cachedJson != null && key.equals(cachedKey) && now - cachedAt < CACHE_MS) return cachedJson;

        ScenarioSettings settings = new ScenarioSettings(RUNS, DAYS, WeatherMix.TYPICAL, NOISE_PCT, FAILURE_PCT, SEED);
        MonteCarloReport mc = runner.run(model, settings);
        cachedJson = toJson(mc, FuelPrices.load(pricesFile));
        cachedKey = key;
        cachedAt = now;
        return cachedJson;
    }

    private static String toJson(MonteCarloReport mc, FuelPrices prices) {
        ControllerSummary smart = mc.smart();
        ControllerSummary base = mc.baseline();
        double litres = mc.dieselKwhAvoided() / prices.kwhPerLitre();
        double extraBatteryWear = (smart.batteryKwhMean() - base.batteryKwhMean()) * BATTERY_WEAR_RS_PER_KWH;
        double rupees = litres * prices.dieselRsPerLitre() - extraBatteryWear;
        double operatorHours = smart.switchingActionsMean() * MINUTES_PER_DECISION / 60.0;

        List<String> assumptions = new ArrayList<>();
        assumptions.add(String.format(Locale.US, "Average of %d random 30-day months of the village as it is now "
                + "(%.0f kW solar, %.0f kW wind, %.0f kWh battery, %.0f kW diesel, %d connected buildings)",
                RUNS, mc.design().solarKw(), mc.design().windKw(), mc.design().batteryKwh(), mc.design().dieselKw(),
                smart.perBuildingOutageHours().size()));
        assumptions.add("Weather: 60% sunny, 30% cloudy, 10% stormy hours, changing like a Markov chain");
        assumptions.add(String.format(Locale.US, "Demand varies randomly by about %.0f%% per hour; each source "
                + "has a %.0f%% chance per day of a 2-6 hour breakdown", NOISE_PCT, FAILURE_PCT));
        assumptions.add("Smart controller: priority order, cheapest source first, and a cautious look-ahead battery reserve "
                + "for the night (plans as if a sunny sky may turn cloudy). Compared with a manual operator who cuts the biggest building first "
                + "(no priorities) and starts the diesel before using the battery");
        assumptions.add(String.format(Locale.US, "Diesel Rs %.1f per litre, %.1f kWh per litre (%s)",
                prices.dieselRsPerLitre(), prices.kwhPerLitre(),
                prices.fromFile() ? "from data/prices.properties" : "default values"));
        assumptions.add("Battery wear Rs 1 per kWh taken out of the battery");
        assumptions.add(String.format(Locale.US, "Operator would spend %.0f minutes per manual switching decision "
                + "(a building switched on or off, or the diesel started or stopped)", MINUTES_PER_DECISION));
        assumptions.add("Equipment purchase costs are the same in both cases, so they are not included");

        List<String> quoted = new ArrayList<>();
        for (String a : assumptions) quoted.add(Json.str(a));
        return "{"
                + Json.field("period", DAYS + " days") + ","
                + Json.field("runs", RUNS) + ","
                + Json.field("dieselLitresSaved", litres) + ","
                + Json.field("rupeesSaved", rupees) + ","
                + Json.field("criticalOutageHoursAvoided", mc.criticalOutageHoursAvoided()) + ","
                + Json.field("unservedKwhAvoided", mc.unservedKwhAvoided()) + ","
                + Json.field("co2KgAvoided", mc.co2KgAvoided()) + ","
                + Json.field("operatorHoursSaved", operatorHours) + ","
                + Json.field("smartLolpPct", smart.lolpPct()) + ","
                + Json.field("baselineLolpPct", base.lolpPct()) + ","
                + "\"assumptions\":" + Json.array(quoted) + ","
                + Json.field("elapsedMs", (int) mc.elapsedMs())
                + "}";
    }
}
