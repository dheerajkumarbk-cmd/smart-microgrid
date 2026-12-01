package microgrid.grid;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

import microgrid.core.Json;
import microgrid.core.NotFoundException;
import microgrid.core.Weather;
import microgrid.db.BuildingRecord;
import microgrid.db.BuildingRepository;
import microgrid.loads.Load;
import microgrid.sources.Battery;
import microgrid.sources.DieselGenerator;
import microgrid.sources.PowerSource;
import microgrid.sources.SolarPanel;
import microgrid.sources.WindTurbine;

/**
 * The BRAIN of the system.
 * COMPOSITION: a Microgrid HAS power sources, HAS buildings and HAS a LoadBalancer.
 * The buildings come from the database through the BuildingRepository INTERFACE
 * (DEPENDENCY INJECTION: the repository is handed in, the grid does not create it).
 *
 * Every hour it follows 4 steps:
 *   1. Ask every source how much it can give       (polymorphism)
 *   2. Give power to buildings by priority          (LoadBalancer)
 *   3. Take that power from the cheapest sources first ("merit order")
 *   4. Store any extra solar/wind in the battery
 */
public final class Microgrid {

    private static final int START_HOUR = 8;
    private static final int HISTORY_HOURS = 24;

    private final List<PowerSource> sources = new ArrayList<>();
    private final List<Load> loads = new ArrayList<>();
    private final LoadBalancer balancer = new LoadBalancer();
    private final List<HourReport> history = new ArrayList<>();
    private Battery battery;

    private final BuildingRepository buildings;

    private int day;          // simulated day number, used when saving hourly readings
    private int hour;
    private Weather weather;
    private HourReport current;

    /**
     * @param buildings where the village buildings are stored
     * @param firstDay  number of the first simulated day (continues after the days already saved)
     */
    public Microgrid(BuildingRepository buildings, int firstDay) {
        this.buildings = buildings;
        this.day = firstDay - 1;   // reset() below moves to firstDay
        reset();
    }

    /** Builds the village grid (buildings from the database) and starts a new day at 08:00. */
    public synchronized void reset() {
        sources.clear();
        loads.clear();
        history.clear();

        battery = new Battery("Lithium Battery Bank", 60, 300, 40);
        sources.add(new SolarPanel("Rooftop Solar Farm", 200));
        sources.add(new WindTurbine("Hilltop Wind Turbine", 40));
        sources.add(battery);
        sources.add(new DieselGenerator("Diesel Backup Generator", 50));

        for (BuildingRecord b : buildings.findAll()) {
            loads.add(b.toLoad());   // the right subclass for each type (FACTORY PATTERN)
        }

        day++;
        hour = START_HOUR;
        weather = Weather.SUNNY;
        battery.saveSnapshot();
        current = simulateHour();
        history.add(current);
    }

    /** Move the clock forward by one hour. */
    public synchronized void nextHour() {
        hour = (hour + 1) % 24;
        if (hour == 0) day++;                          // midnight: a new day begins
        if (weatherProvider != null) {                 // live mode: real weather decides
            Weather live = weatherProvider.get();
            if (live != null) weather = live;
        }
        battery.saveSnapshot();
        current = simulateHour();
        history.add(current);
        if (history.size() > HISTORY_HOURS) history.remove(0);
        for (Consumer<HourReport> l : hourListeners) l.accept(current);   // AI, notifications...
    }

    // ----- plug-in points (OBSERVER pattern): other modules hook in without editing this class -----
    private final List<Consumer<HourReport>> hourListeners = new CopyOnWriteArrayList<>();
    private volatile Supplier<Weather> weatherProvider;   // null = manual weather

    /** Called after every simulated hour with that hour's report. */
    public void addHourListener(Consumer<HourReport> listener) { hourListeners.add(listener); }

    /** Live mode: when set, the weather for each new hour comes from this provider. null = manual. */
    public synchronized void setWeatherProvider(Supplier<Weather> provider) {
        this.weatherProvider = provider;
        if (provider != null) {
            Weather live = provider.get();
            if (live != null) setWeather(live);
        }
    }

    public boolean isLiveMode() { return weatherProvider != null; }

    public synchronized void setWeather(Weather newWeather) {
        weather = newWeather;
        recalculateCurrentHour();
    }

    // ----- building changes (the database is updated first by BuildingService) -----

    /** A new building joins the grid; the current hour is calculated again. */
    public synchronized void addLoad(Load load) {
        loads.add(load);
        recalculateCurrentHour();
    }

    /** Swaps a building for an edited version with the same id (name, power ...). */
    public synchronized void replaceLoad(Load edited) {
        loads.set(indexOf(edited.getId()), edited);
        recalculateCurrentHour();
    }

    public synchronized void removeLoad(int id) {
        loads.remove(indexOf(id));
        recalculateCurrentHour();
    }

    /** Operator connects / disconnects a building (Switchable interface). */
    public synchronized void setLoadConnected(int id, boolean connected) {
        Load load = loads.get(indexOf(id));
        if (connected) load.turnOn(); else load.turnOff();
        recalculateCurrentHour();
    }

    private int indexOf(int id) {
        for (int i = 0; i < loads.size(); i++) {
            if (loads.get(i).getId() == id) return i;
        }
        throw new NotFoundException("No building with id " + id + " in the grid");
    }

    /** Re-run the current hour after a change (battery is restored first). */
    private void recalculateCurrentHour() {
        battery.restoreSnapshot();
        current = simulateHour();
        history.set(history.size() - 1, current);
    }

    private HourReport simulateHour() {
        List<String> events = new ArrayList<>();

        // STEP 1: how much can each source give right now? (POLYMORPHISM)
        double totalAvailable = 0;
        double renewableAvailable = 0;
        for (PowerSource s : sources) {
            double kw = s.getAvailablePower(hour, weather);
            totalAvailable += kw;
            if (s.isRenewable()) renewableAvailable += kw;
        }

        double totalDemand = 0;
        for (Load l : loads) {
            if (l.isOn()) totalDemand += l.getDemand(hour);
        }

        // STEP 2: decide which buildings get power
        List<Decision> decisions = new ArrayList<>();
        double used = balancer.distribute(loads, totalAvailable, hour, events, decisions);

        // STEP 3: merit order - use the cheapest sources first
        List<PowerSource> meritOrder = new ArrayList<>(sources);
        meritOrder.sort(Comparator.comparingDouble(PowerSource::getCostPerKwh));

        List<Dispatch> dispatches = new ArrayList<>();
        double remaining = used;
        double cost = 0, co2 = 0, renewableUsed = 0;
        for (PowerSource s : meritOrder) {
            double give = Math.min(remaining, s.getAvailablePower(hour, weather));
            s.deliver(give);                         // each source reacts in its own way
            if (give > 0.05) {
                dispatches.add(new Dispatch(s.getName(), s.getType(), give, give * s.getCostPerKwh()));
            }
            remaining -= give;
            cost += give * s.getCostPerKwh();
            co2 += give * s.getCo2PerKwh();
            if (s.isRenewable()) renewableUsed += give;
            if (give > 0.5 && !s.isRenewable()) {
                events.add(String.format("%s supplying %.0f kW", s.getName(), give));
            }
        }

        // STEP 4: store leftover clean energy in the battery
        double surplus = renewableAvailable - renewableUsed;
        double stored = 0, wasted = 0;
        if (surplus > 0.5) {
            stored = battery.charge(surplus);
            wasted = surplus - stored;
            if (stored > 0.5) {
                events.add(String.format("Surplus %.0f kW of clean energy stored in battery", stored));
            }
            if (wasted > 0.5) {
                events.add(String.format("%.0f kW of clean energy wasted - battery full or charging limit reached",
                        wasted));
            }
        }

        if (battery.getChargePercent() < 20) {
            events.add(String.format("WARNING: battery low (%.0f%%)", battery.getChargePercent()));
        }

        return new HourReport(hour, totalDemand, used, totalAvailable, renewableUsed,
                cost, co2, battery.getChargePercent(), stored, wasted,
                events, decisions, dispatches);
    }

    // ----- read-only views used by other modules (AI, live data) -----
    public synchronized int getDay()                { return day; }
    public synchronized int getHour()               { return hour; }
    public synchronized Weather getWeather()        { return weather; }
    public synchronized HourReport getCurrentReport() { return current; }
    public synchronized List<HourReport> getHistory() { return List.copyOf(history); }
    public synchronized List<PowerSource> getSources() { return List.copyOf(sources); }
    public synchronized List<Load> getLoads()         { return List.copyOf(loads); }

    /** Full state of the grid as JSON for the dashboard. */
    public synchronized String toJson() {
        List<String> src = new ArrayList<>();
        for (PowerSource s : sources) src.add(s.toJson(hour, weather));

        List<String> lds = new ArrayList<>();
        for (Load l : loads) lds.add(l.toJson(hour));

        List<String> hist = new ArrayList<>();
        for (HourReport r : history) hist.add(r.toHistoryJson());

        return "{"
                + Json.field("hour", hour) + ","
                + Json.field("weather", weather.name()) + ","
                + Json.field("liveMode", isLiveMode()) + ","
                + "\"report\":" + current.toJson() + ","
                + "\"sources\":" + Json.array(src) + ","
                + "\"loads\":" + Json.array(lds) + ","
                + "\"history\":" + Json.array(hist)
                + "}";
    }
}
