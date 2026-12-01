package microgrid.sim;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import microgrid.core.Weather;
import microgrid.grid.Microgrid;
import microgrid.loads.Load;
import microgrid.sources.Battery;
import microgrid.sources.PowerSource;

/**
 * An immutable SNAPSHOT of the live grid, taken once, so that thousands of
 * "what if" scenarios can run without ever touching (or locking) the real grid.
 *
 * @param buildings           the connected buildings and their 24-hour demand
 * @param design              the equipment sizes
 * @param startHour           the first simulated hour (the hour after the live clock)
 * @param batteryStartPercent battery level when the simulation starts
 * @param startWeather        weather right now; the random weather chain starts from it
 */
public record GridModel(List<BuildingProfile> buildings, SystemDesign design, int startHour,
                        double batteryStartPercent, Weather startWeather) {

    public GridModel {
        buildings = List.copyOf(buildings);
    }

    /** Reads the live grid once and freezes everything the simulation needs. */
    public static GridModel of(Microgrid grid) {
        int hour = grid.getHour();
        Weather weather = grid.getWeather();

        List<BuildingProfile> buildings = new ArrayList<>();
        for (Load load : grid.getLoads()) {
            if (!load.isOn()) continue;               // disconnected buildings use no power
            double[] day = new double[24];
            for (int h = 0; h < 24; h++) day[h] = load.getDemand(h);
            buildings.add(new BuildingProfile(load.getName(), load.getPriority(), day));
        }

        double solar = 0, wind = 0, diesel = 0, storage = 0, rate = 0, storedKwh = 0;
        for (PowerSource s : grid.getSources()) {
            switch (s.getType()) {
                case "Solar" -> solar += s.getCapacityKw();
                case "Wind" -> wind += s.getCapacityKw();
                case "Diesel" -> diesel += s.getCapacityKw();
                case "Battery" -> {
                    rate += s.getCapacityKw();
                    if (s instanceof Battery b) {
                        storage += b.getStorageKwh();
                        storedKwh += b.getStorageKwh() * b.getChargePercent() / 100.0;
                    }
                }
                default -> { }                       // an unknown kind of source is ignored
            }
        }
        double percent = storage > 0 ? storedKwh / storage * 100.0 : 0;
        SystemDesign design = new SystemDesign(solar, wind, storage, rate, diesel);
        // The current hour is already decided on the live grid, so scenarios start at the next one.
        return new GridModel(buildings, design, (hour + 1) % 24, percent, weather);
    }

    /** The same village with different equipment sizes. */
    public GridModel withDesign(SystemDesign newDesign) {
        return new GridModel(buildings, newDesign, startHour, batteryStartPercent, startWeather);
    }

    /** A short text that changes whenever the buildings or sizes change (used as a cache key). */
    public String signature() {
        StringBuilder sb = new StringBuilder(design.toString()).append('|').append(startHour);
        for (BuildingProfile b : buildings) {
            sb.append('|').append(b.name()).append(':').append(b.priority()).append(':')
              .append(Arrays.hashCode(b.hourlyKw()));
        }
        return sb.toString();
    }
}
