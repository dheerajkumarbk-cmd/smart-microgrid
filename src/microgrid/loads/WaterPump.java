package microgrid.loads;

import microgrid.core.Priority;

/**
 * A WaterPump IS A Load. It fills the village water tank twice a day:
 * in the morning (5:00 - 9:00) and in the evening (17:00 - 20:00).
 * The rest of the time it only keeps the pressure up (10% of its rating).
 */
public class WaterPump extends Load {

    private static final double STANDBY_SHARE = 0.10;

    public WaterPump(int id, String name, double ratedKw) { super(id, name, ratedKw); }

    @Override
    public double getDemand(int hour) {
        boolean pumping = (hour >= 5 && hour <= 9) || (hour >= 17 && hour <= 20);
        return pumping ? getRatedKw() : getRatedKw() * STANDBY_SHARE;
    }

    @Override
    public Priority getPriority() { return Priority.HIGH; }   // clean water is essential

    @Override
    public String getType() { return "WaterPump"; }
}
