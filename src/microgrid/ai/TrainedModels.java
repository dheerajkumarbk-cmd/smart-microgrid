package microgrid.ai;

import microgrid.core.Json;
import microgrid.core.Weather;

/**
 * The three trained models plus how good they are (immutable).
 *
 * @param demandMaeKw    average error of the demand model on hours it never saw (kW)
 * @param trainedOnHours how many hours of data the final models learned from
 */
public record TrainedModels(RegressionModel demand, RegressionModel solar, RegressionModel wind,
                            FeatureBuilder demandFeatures, FeatureBuilder solarFeatures, FeatureBuilder windFeatures,
                            double demandMaeKw, double solarMaeKw, double windMaeKw,
                            int trainedOnHours, double lambda) {

    public static final String NAME = "Ridge regression on hour-of-day + weather features";

    // A power value can never be negative, so predictions are cut at 0.
    public double predictDemand(int hour, Weather w) {
        return Math.max(0, demand.predict(demandFeatures.build(hour, w)));
    }

    public double predictSolar(int hour, Weather w) {
        return Math.max(0, solar.predict(solarFeatures.build(hour, w)));
    }

    public double predictWind(int hour, Weather w) {
        return Math.max(0, wind.predict(windFeatures.build(hour, w)));
    }

    /** The "model" part of /api/ai/forecast. */
    public String toJson() {
        return "{"
                + Json.field("name", NAME) + ","
                + Json.field("trainedOnHours", trainedOnHours) + ","
                + Json.field("maeKw", demandMaeKw) + ","
                + "\"maeByModel\":{"
                + Json.field("demand", demandMaeKw) + ","
                + Json.field("solar", solarMaeKw) + ","
                + Json.field("wind", windMaeKw) + "},"
                + Json.field("lambda", lambda)
                + "}";
    }
}
