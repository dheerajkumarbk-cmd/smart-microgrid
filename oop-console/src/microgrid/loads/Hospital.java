package microgrid.loads;

import microgrid.core.Priority;

/** A Hospital IS A Load. Needs its full rating 24 hours a day - lives depend on it. */
public class Hospital extends Load {

    public Hospital(int id, String name, double ratedKw) { super(id, name, ratedKw); }

    @Override
    public double getDemand(int hour) { return getRatedKw(); } // same day and night

    @Override
    public Priority getPriority() { return Priority.CRITICAL; }

    @Override
    public String getType() { return "Hospital"; }
}
