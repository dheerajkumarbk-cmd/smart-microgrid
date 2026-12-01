package microgrid.ai;

import java.util.ArrayList;
import java.util.List;

import microgrid.core.Weather;

/**
 * Plays the coming hours forward with the SAME rules the grid uses,
 * starting from today's battery level and using the models' predictions.
 *
 * For each hour:
 *   battery can give  = min(battery max rate, energy stored)
 *   capacity          = solar + wind + battery can give + diesel size
 *   shortage          = max(0, demand - capacity)
 *   if solar + wind >= demand: the extra charges the battery (up to its max rate
 *                              and free space); what is left is wasted ("curtailed")
 *   otherwise:                 the battery covers the gap (up to its max rate and
 *                              what it holds), then diesel covers the rest
 */
final class EnergyProjection {

    private EnergyProjection() { } // only static methods

    static List<ForecastPoint> run(GridSnapshot grid, TrainedModels models, List<Weather> weatherAhead) {
        double solarMax = grid.capacity("Solar");
        double windMax = grid.capacity("Wind");
        double dieselMax = grid.capacity("Diesel");
        double rate = grid.batteryRateKw();
        double storage = grid.batteryStorageKwh();
        double stored = grid.batteryStoredKwh();

        List<ForecastPoint> points = new ArrayList<>();
        for (int i = 0; i < weatherAhead.size(); i++) {
            int hour = (grid.hour() + 1 + i) % 24;
            Weather weather = weatherAhead.get(i);

            double demand = models.predictDemand(hour, weather);
            double solar = Math.min(solarMax, models.predictSolar(hour, weather));
            double wind = Math.min(windMax, models.predictWind(hour, weather));
            double renewable = solar + wind;
            double batteryKw = Math.min(rate, stored);
            double capacity = renewable + batteryKw + dieselMax;
            double shortage = Math.max(0, demand - capacity);

            double diesel = 0, curtailed = 0;
            if (renewable >= demand) {
                double surplus = renewable - demand;
                double charge = Math.min(surplus, Math.min(rate, storage - stored));
                stored += charge;
                curtailed = surplus - charge;
            } else {
                double gap = demand - renewable;
                double fromBattery = Math.min(gap, batteryKw);
                stored -= fromBattery;
                diesel = Math.min(gap - fromBattery, dieselMax);
            }
            double percent = storage > 0 ? stored / storage * 100 : 0;
            points.add(new ForecastPoint(hour, weather, demand, solar, wind, capacity, shortage,
                    batteryKw, diesel, curtailed, percent));
        }
        return points;
    }
}
