package microgrid.grid;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import microgrid.core.Weather;
import microgrid.loads.Factory;
import microgrid.loads.Home;
import microgrid.loads.Hospital;
import microgrid.loads.Load;
import microgrid.loads.School;
import microgrid.sources.Battery;
import microgrid.sources.DieselGenerator;
import microgrid.sources.PowerSource;
import microgrid.sources.SolarPanel;
import microgrid.sources.WindTurbine;

/**
 * The "brain" of the microgrid. Every hour it follows 4 steps:
 *   1. MEASURE  - ask every source how much it can give (POLYMORPHISM)
 *   2. PRIORITY - the LoadBalancer serves buildings Critical first, cuts the rest
 *   3. MERIT ORDER - take the power from the cheapest source first
 *   4. STORE    - put spare solar / wind energy into the battery
 *
 * COMPOSITION: a Microgrid HAS sources, buildings and a LoadBalancer.
 */
public class Microgrid {

    public static final int START_HOUR = 8;

    private final List<PowerSource> sources = new ArrayList<>();
    private final List<Load> loads = new ArrayList<>();
    private final List<GridListener> listeners = new ArrayList<>();
    private final LoadBalancer balancer = new LoadBalancer();
    private Battery battery;
    private int hour;
    private int nextId;
    private Weather weather;
    private HourReport current;

    public Microgrid() {
        reset();
    }

    /** The demo village: 4 sources, 4 buildings, a new day at 08:00. */
    public final void reset() {
        sources.clear();
        loads.clear();
        battery = new Battery("Lithium Battery Bank", 60, 300, 40);
        sources.add(new SolarPanel("Rooftop Solar Farm", 200));
        sources.add(new WindTurbine("Hilltop Wind Turbine", 40));
        sources.add(battery);
        sources.add(new DieselGenerator("Diesel Backup Generator", 50));
        nextId = 1;
        loads.add(new Hospital(nextId++, "City Hospital", 30));
        loads.add(new School(nextId++, "Government School", 25));
        loads.add(new Home(nextId++, "Residential Colony", 45));
        loads.add(new Factory(nextId++, "Textile Factory", 60));
        hour = START_HOUR;
        weather = Weather.SUNNY;
        battery.saveSnapshot();
        current = simulateHour();
    }

    /** OBSERVER: register someone who wants to hear about every new hour. */
    public void addListener(GridListener listener) { listeners.add(listener); }

    /** Move the clock forward by one hour and tell every listener. */
    public HourReport nextHour() {
        hour = (hour + 1) % 24;
        battery.saveSnapshot();
        current = simulateHour();
        for (GridListener l : listeners) l.hourFinished(current);
        return current;
    }

    public void setWeather(Weather newWeather) {
        weather = newWeather;
        recalculateCurrentHour();
    }

    /** A new building joins the grid. The id is given by the grid. */
    public Load addBuilding(Load load) {
        loads.add(load);
        recalculateCurrentHour();
        return load;
    }

    public int nextBuildingId() { return nextId++; }

    /** Operator connects / disconnects a building (Switchable interface). */
    public Load toggleBuilding(int id) {
        Load load = find(id);
        if (load.isOn()) load.turnOff(); else load.turnOn();
        recalculateCurrentHour();
        return load;
    }

    public Load removeBuilding(int id) {
        Load load = find(id);
        loads.remove(load);
        recalculateCurrentHour();
        return load;
    }

    private Load find(int id) {
        for (Load l : loads) if (l.getId() == id) return l;
        throw new BuildingNotFoundException(id);
    }

    /** Re-run the current hour after a change (the battery is put back first). */
    private void recalculateCurrentHour() {
        battery.restoreSnapshot();
        current = simulateHour();
    }

    private HourReport simulateHour() {
        List<String> events = new ArrayList<>();

        // STEP 1: how much can each source give? (each subclass answers differently)
        double totalAvailable = 0, renewableAvailable = 0;
        for (PowerSource s : sources) {
            double kw = s.getAvailablePower(hour, weather);
            totalAvailable += kw;
            if (s.isRenewable()) renewableAvailable += kw;
        }
        double totalDemand = 0;
        for (Load l : loads) if (l.isOn()) totalDemand += l.getDemand(hour);

        // STEP 2: who gets power? (priority order, load shedding)
        List<Decision> decisions = new ArrayList<>();
        double used = balancer.distribute(loads, totalAvailable, hour, events, decisions);

        // STEP 3: merit order - cheapest source first
        List<PowerSource> meritOrder = new ArrayList<>(sources);
        meritOrder.sort(Comparator.comparingDouble(PowerSource::getCostPerKwh));
        List<String> dispatches = new ArrayList<>();
        double remaining = used, cost = 0, co2 = 0, renewableUsed = 0;
        for (PowerSource s : meritOrder) {
            double give = Math.min(remaining, s.getAvailablePower(hour, weather));
            s.deliver(give);                       // each source reacts in its own way (OVERRIDING)
            if (give > 0.05) dispatches.add(String.format("%-26s %6.1f kW   Rs %6.1f", s.getName(), give, give * s.getCostPerKwh()));
            remaining -= give;
            cost += give * s.getCostPerKwh();
            co2 += give * s.getCo2PerKwh();
            if (s.isRenewable()) renewableUsed += give;
        }

        // STEP 4: store spare clean energy
        double surplus = renewableAvailable - renewableUsed, stored = 0, wasted = 0;
        if (surplus > 0.5) {
            stored = battery.charge(surplus);
            wasted = surplus - stored;
            if (stored > 0.5) events.add(String.format("%.0f kW of spare clean energy stored in the battery", stored));
            if (wasted > 0.5) events.add(String.format("%.0f kW of clean energy wasted (battery full or at its charging limit)", wasted));
        }
        if (battery.getChargePercent() < 20) {
            events.add(String.format("WARNING: battery low (%.0f%%)", battery.getChargePercent()));
        }
        return new HourReport(hour, totalDemand, used, totalAvailable, renewableUsed, cost, co2,
                battery.getChargePercent(), stored, wasted, events, decisions, dispatches);
    }

    public int getHour()                { return hour; }
    public Weather getWeather()         { return weather; }
    public HourReport getCurrentReport(){ return current; }
    public List<PowerSource> getSources(){ return List.copyOf(sources); }   // read-only copies:
    public List<Load> getLoads()        { return List.copyOf(loads); }      // ENCAPSULATION
}
