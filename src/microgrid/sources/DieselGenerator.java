package microgrid.sources;

import microgrid.core.Json;
import microgrid.core.Switchable;
import microgrid.core.Weather;

/**
 * INHERITANCE + INTERFACE: a DieselGenerator IS A PowerSource
 * and also IS Switchable (it starts and stops).
 * Always available as backup, but expensive and polluting.
 */
public class DieselGenerator extends PowerSource implements Switchable {

    private static final double FUEL_COST_PER_KWH = 25.0; // Rupees
    private static final double CO2_PER_KWH = 0.8;        // kg

    private boolean running = false;

    public DieselGenerator(String name, double capacityKw) {
        super(name, capacityKw, FUEL_COST_PER_KWH);
    }

    @Override
    public double getAvailablePower(int hour, Weather weather) {
        return getCapacityKw(); // weather does not matter for diesel
    }

    @Override
    public void deliver(double kw) {
        super.deliver(kw);
        if (kw > 0) turnOn(); else turnOff(); // starts only when needed
    }

    @Override
    public double getCo2PerKwh() { return CO2_PER_KWH; } // OVERRIDES the default 0

    @Override public void turnOn()   { running = true; }
    @Override public void turnOff()  { running = false; }
    @Override public boolean isOn()  { return running; }

    @Override
    public String getType() { return "Diesel"; }

    @Override
    public boolean isRenewable() { return false; }

    @Override
    protected String extraJson() {
        return "," + Json.field("running", running);
    }
}
