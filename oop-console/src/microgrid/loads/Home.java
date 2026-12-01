package microgrid.loads;

import microgrid.core.Priority;

/**
 * Homes ARE A Load. Demand peaks in the evening (lights, TV, cooking).
 * For a 45 kW colony: 10 kW at night, 20 kW by day, 45 kW from 18:00 to 22:00.
 */
public class Home extends Load {

    private static final double REFERENCE_KW = 45;  // the shape below is described for 45 kW of homes

    public Home(int id, String name, double ratedKw) { super(id, name, ratedKw); }

    @Override
    public double getDemand(int hour) {
        if (hour <= 5)  return portion(10, REFERENCE_KW);  // night: everyone asleep
        if (hour <= 17) return portion(20, REFERENCE_KW);  // daytime
        if (hour <= 22) return getRatedKw();               // evening peak
        return portion(20, REFERENCE_KW);                  // late night
    }

    @Override
    public Priority getPriority() { return Priority.MEDIUM; }

    @Override
    public String getType() { return "Home"; }
}
