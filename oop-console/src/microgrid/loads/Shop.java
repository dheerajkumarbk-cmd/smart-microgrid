package microgrid.loads;

import microgrid.core.Priority;

/**
 * A Shop IS A Load. Open from 9:00 to 21:00 (full rating);
 * when closed only a fridge and a night light stay on (10% of the rating).
 */
public class Shop extends Load {

    private static final double CLOSED_SHARE = 0.10;

    public Shop(int id, String name, double ratedKw) { super(id, name, ratedKw); }

    @Override
    public double getDemand(int hour) {
        boolean open = hour >= 9 && hour <= 21;
        return open ? getRatedKw() : getRatedKw() * CLOSED_SHARE;
    }

    @Override
    public Priority getPriority() { return Priority.MEDIUM; }

    @Override
    public String getType() { return "Shop"; }
}
