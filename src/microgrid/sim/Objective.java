package microgrid.sim;

import java.util.Locale;

/**
 * What the optimiser should care about most. Each objective puts a different
 * "price" on power cuts, which changes the balance between spending money on
 * equipment and keeping the lights on.
 *
 * @param unservedRsPerKwh penalty for each kWh a building wanted but did not get
 * @param criticalRsPerHour extra penalty for each hour a critical building (hospital) is dark
 */
public enum Objective {
    COST(20, 20_000),             // cheapest system; some load shedding is accepted
    BALANCED(100, 200_000),       // a typical "value of lost load" for Indian villages
    RELIABILITY(500, 2_000_000);  // almost no cuts, whatever the price

    private final double unservedRsPerKwh;
    private final double criticalRsPerHour;

    Objective(double unservedRsPerKwh, double criticalRsPerHour) {
        this.unservedRsPerKwh = unservedRsPerKwh;
        this.criticalRsPerHour = criticalRsPerHour;
    }

    public double unservedRsPerKwh()  { return unservedRsPerKwh; }
    public double criticalRsPerHour() { return criticalRsPerHour; }

    /** Reads "cost", "balanced" or "reliability" (any letter case). */
    public static Objective parse(String text) {
        try {
            return valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("objective must be \"cost\", \"balanced\" or \"reliability\".");
        }
    }
}
