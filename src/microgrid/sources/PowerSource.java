package microgrid.sources;

import microgrid.core.Json;
import microgrid.core.Weather;

/**
 * ABSTRACT CLASS: the common idea of "something that produces electricity".
 * You can never create a plain PowerSource - only a real one like
 * SolarPanel, WindTurbine, Battery or DieselGenerator.
 */
public abstract class PowerSource {

    // ENCAPSULATION: fields are private, read only through getters
    private final String name;
    private final double capacityKw;   // the most power it can ever give
    private final double costPerKwh;   // running cost in Rupees per kWh
    private double outputKw;           // what it actually gave this hour

    protected PowerSource(String name, double capacityKw, double costPerKwh) {
        if (capacityKw <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.name = name;
        this.capacityKw = capacityKw;
        this.costPerKwh = costPerKwh;
    }

    /**
     * ABSTRACT METHOD: how much power (kW) this source CAN give right now.
     * Every child class answers this in its own way -> POLYMORPHISM.
     */
    public abstract double getAvailablePower(int hour, Weather weather);

    /** Short type name, e.g. "Solar". */
    public abstract String getType();

    /** Is this a clean, renewable source? */
    public abstract boolean isRenewable();

    /** kg of CO2 released per kWh. Clean sources keep this default of 0. */
    public double getCo2PerKwh() {
        return 0.0;
    }

    /**
     * The grid asks this source to deliver some power for one hour.
     * Child classes OVERRIDE this to add their own behaviour
     * (the battery drains, the diesel engine starts).
     */
    public void deliver(double kw) {
        this.outputKw = kw;
    }

    /** Extra JSON fields a child class wants to show on the dashboard. */
    protected String extraJson() {
        return "";
    }

    public String getName()        { return name; }
    public double getCapacityKw()  { return capacityKw; }
    public double getCostPerKwh()  { return costPerKwh; }
    public double getOutputKw()    { return outputKw; }

    public String toJson(int hour, Weather weather) {
        return "{"
                + Json.field("name", name) + ","
                + Json.field("type", getType()) + ","
                + Json.field("renewable", isRenewable()) + ","
                + Json.field("capacity", capacityKw) + ","
                + Json.field("available", getAvailablePower(hour, weather)) + ","
                + Json.field("output", outputKw) + ","
                + Json.field("costPerKwh", costPerKwh) + ","
                + Json.field("co2PerKwh", getCo2PerKwh())
                + extraJson()
                + "}";
    }
}
