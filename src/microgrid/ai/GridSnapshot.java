package microgrid.ai;

import java.util.Comparator;
import java.util.List;

import microgrid.core.Weather;
import microgrid.grid.Microgrid;
import microgrid.loads.Load;
import microgrid.sources.Battery;
import microgrid.sources.PowerSource;

/**
 * A photo of the grid at one moment: everything the AI needs, read once.
 *
 * WHY: the grid can change while the AI is thinking (a building is added, the
 * battery drains). Working from one photo keeps the AI's numbers consistent, and
 * the AI never has to lock the grid while it trains or forecasts.
 */
public record GridSnapshot(int hour, Weather weather, boolean liveMode,
                           List<Load> loads, List<PowerSource> sources,
                           double batteryStoredKwh, double batteryStorageKwh, double batteryRateKw) {

    public GridSnapshot {
        loads = List.copyOf(loads);
        sources = List.copyOf(sources);
    }

    public static GridSnapshot of(Microgrid grid) {
        List<PowerSource> sources = grid.getSources();
        double stored = 0, storage = 0, rate = 0;
        for (PowerSource s : sources) {
            if (s instanceof Battery b) {
                stored += b.getChargeKwh();
                storage += b.getStorageKwh();
                rate += b.getCapacityKw();
            }
        }
        return new GridSnapshot(grid.getHour(), grid.getWeather(), grid.isLiveMode(),
                grid.getLoads(), sources, stored, storage, rate);
    }

    /** Total demand of the connected buildings at an hour. */
    public double connectedDemand(int hour) {
        return loads.stream().filter(Load::isOn).mapToDouble(l -> l.getDemand(hour)).sum();
    }

    /** What all sources of one type ("Solar", "Wind") could give at an hour and weather. */
    public double available(String type, int hour, Weather weather) {
        return sources.stream().filter(s -> s.getType().equals(type))
                .mapToDouble(s -> s.getAvailablePower(hour, weather)).sum();
    }

    /** Biggest possible output of all sources of one type. */
    public double capacity(String type) {
        return sources.stream().filter(s -> s.getType().equals(type))
                .mapToDouble(PowerSource::getCapacityKw).sum();
    }

    /**
     * A text that changes whenever the buildings or sources change
     * (added, removed, connected, disconnected or re-rated). Used to know when to retrain.
     */
    public String signature() {
        StringBuilder sb = new StringBuilder();
        loads.stream().sorted(Comparator.comparing(Load::getName)).forEach(l -> {
            double dailyKwh = 0;
            for (int h = 0; h < 24; h++) dailyKwh += l.getDemand(h);
            sb.append(l.getName()).append('|').append(l.getType()).append('|')
              .append(l.isOn()).append('|').append(dailyKwh).append(';');
        });
        for (PowerSource s : sources) {
            sb.append(s.getName()).append('|').append(s.getCapacityKw()).append(';');
        }
        return sb.toString();
    }
}
