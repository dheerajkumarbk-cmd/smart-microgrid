package microgrid.loads;

import microgrid.core.Priority;

/**
 * A School IS A Load. Uses its full rating only during school hours (8:00 - 16:00);
 * otherwise only security lights (3 kW for a 25 kW school).
 */
public class School extends Load {

    private static final double REFERENCE_KW = 25;  // the shape below is described for a 25 kW school
    private static final double CLOSED_KW = 3;      // security lights only

    public School(int id, String name, double ratedKw) { super(id, name, ratedKw); }

    @Override
    public double getDemand(int hour) {
        boolean schoolOpen = hour >= 8 && hour <= 16;
        return schoolOpen ? getRatedKw() : portion(CLOSED_KW, REFERENCE_KW);
    }

    @Override
    public Priority getPriority() { return Priority.HIGH; }

    @Override
    public String getType() { return "School"; }
}
