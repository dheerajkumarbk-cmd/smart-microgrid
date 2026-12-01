package microgrid.loads;

import microgrid.core.Priority;

/**
 * StreetLights ARE A Load. They are on only when it is dark
 * (18:00 in the evening to 6:00 in the morning) and use nothing by day.
 */
public class StreetLights extends Load {

    public StreetLights(int id, String name, double ratedKw) { super(id, name, ratedKw); }

    @Override
    public double getDemand(int hour) {
        boolean dark = hour >= 18 || hour <= 6;
        return dark ? getRatedKw() : 0;
    }

    @Override
    public Priority getPriority() { return Priority.HIGH; }   // safety on the roads at night

    @Override
    public String getType() { return "StreetLights"; }
}
