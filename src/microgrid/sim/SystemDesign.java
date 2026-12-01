package microgrid.sim;

import microgrid.core.Json;

/**
 * The SIZE of the equipment in a scenario: how big the solar farm, wind turbine,
 * battery and diesel generator are. A value of 0 means "not installed".
 * The optimiser searches over solarKw, batteryKwh and dieselKw; wind stays as built.
 *
 * @param batteryRateKw fastest the battery can charge or discharge (kW)
 */
public record SystemDesign(double solarKw, double windKw, double batteryKwh, double batteryRateKw, double dieselKw) {

    /** Battery rate as a share of its size when the grid has no battery to copy it from. */
    private static final double DEFAULT_RATE_PER_KWH = 0.2;

    public SystemDesign {
        if (solarKw < 0 || windKw < 0 || batteryKwh < 0 || batteryRateKw < 0 || dieselKw < 0) {
            throw new IllegalArgumentException("Equipment sizes cannot be negative");
        }
    }

    /**
     * A new design with other solar, battery and diesel sizes. The battery keeps the
     * same "speed per kWh" (C-rate) as now, so a bigger battery can also charge faster.
     */
    public SystemDesign resize(double newSolarKw, double newBatteryKwh, double newDieselKw) {
        double ratePerKwh = batteryKwh > 0 ? batteryRateKw / batteryKwh : DEFAULT_RATE_PER_KWH;
        return new SystemDesign(newSolarKw, windKw, newBatteryKwh, newBatteryKwh * ratePerKwh, newDieselKw);
    }

    /** The three sizes the optimiser works on, as JSON fields (no braces). */
    public String sizeFields() {
        return Json.field("solarKw", solarKw) + ","
                + Json.field("batteryKwh", batteryKwh) + ","
                + Json.field("dieselKw", dieselKw);
    }
}
