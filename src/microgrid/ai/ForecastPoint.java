package microgrid.ai;

import microgrid.core.Json;
import microgrid.core.Weather;

/**
 * The forecast for ONE future hour (immutable). All power values are kW.
 *
 * @param batteryKw      what the battery can give at the start of the hour
 * @param dieselKw       what the diesel generator will probably have to make
 * @param curtailedKw    clean energy that can be neither used nor stored (wasted)
 * @param batteryPercent battery level at the END of the hour
 */
public record ForecastPoint(int hour, Weather weather, double demand, double solar, double wind,
                            double capacity, double shortage, double batteryKw, double dieselKw,
                            double curtailedKw, double batteryPercent) {

    public double renewable() {
        return solar + wind;
    }

    public String toJson() {
        return "{"
                + Json.field("hour", hour) + ","
                + Json.field("weather", weather.name()) + ","
                + Json.field("demand", demand) + ","
                + Json.field("solar", solar) + ","
                + Json.field("wind", wind) + ","
                + Json.field("renewable", renewable()) + ","
                + Json.field("capacity", capacity) + ","
                + Json.field("shortage", shortage) + ","
                + Json.field("diesel", dieselKw) + ","
                + Json.field("curtailed", curtailedKw) + ","
                + Json.field("batteryPercent", batteryPercent)
                + "}";
    }
}
