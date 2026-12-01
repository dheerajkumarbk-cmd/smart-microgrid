package microgrid.loads;

import microgrid.core.JsonBuilder;
import microgrid.core.Priority;
import microgrid.core.Switchable;

/**
 * ABSTRACT CLASS: the common idea of "a building that uses electricity".
 * Each real building type (Hospital, School, Home, Factory ...) decides its own
 * daily demand and its priority -> POLYMORPHISM.
 *
 * Every building has a "rated" power (ratedKw, stored in the database): the most it
 * normally uses. A building type only describes the SHAPE of its day, for example
 * "a school uses its full rating during classes and 12% of it otherwise".
 * So a 50 kW school simply uses twice as much as a 25 kW school.
 */
public abstract class Load implements Switchable {

    private final int id;              // primary key of the building in the database
    private final String name;
    private final double ratedKw;      // the building's full power need
    private boolean connected = true;  // operator can disconnect a building
    private boolean powered = false;   // decided by the LoadBalancer each hour

    protected Load(int id, String name, double ratedKw) {
        if (ratedKw <= 0) throw new IllegalArgumentException("Rated power must be positive");
        this.id = id;
        this.name = name;
        this.ratedKw = ratedKw;
    }

    /** How much power (kW) this building needs at a given hour. */
    public abstract double getDemand(int hour);

    /** How important this building is when power is short. */
    public abstract Priority getPriority();

    /** Short type name, e.g. "Hospital". */
    public abstract String getType();

    /**
     * Helper for the child classes: scales a part of a reference rating to this
     * building's own rating. Example for a home rated 45 kW: portion(10, 45) = 10 kW,
     * and for a home rated 90 kW the same call gives 20 kW.
     */
    protected double portion(double partKw, double referenceKw) {
        return ratedKw * partKw / referenceKw;
    }

    // ----- Switchable (INTERFACE) -----
    @Override public void turnOn()  { connected = true; }
    @Override public void turnOff() { connected = false; powered = false; }
    @Override public boolean isOn() { return connected; }

    /** A disconnected building can never be powered. */
    public void setPowered(boolean powered) {
        this.powered = connected && powered;
    }

    public boolean isPowered()  { return powered; }
    public String getName()     { return name; }
    public int getId()          { return id; }
    public double getRatedKw()  { return ratedKw; }

    public String toJson(int hour) {
        return new JsonBuilder()
                .add("id", id)
                .add("name", name)
                .add("type", getType())
                .add("priority", getPriority().getLabel())
                .add("priorityRank", getPriority().getRank())
                .add("ratedKw", ratedKw)
                .add("demand", getDemand(hour))
                .add("connected", connected)
                .add("powered", powered)
                .build();
    }
}
