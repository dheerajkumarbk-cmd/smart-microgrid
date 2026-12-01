package microgrid.loads;

import microgrid.core.Priority;

/**
 * A Factory IS A Load. Biggest consumer, but lowest priority:
 * it is the first to be cut when power is short.
 * Full rating during the work shift (6:00 - 21:00), idle machines otherwise
 * (10 kW for a 60 kW factory).
 */
public class Factory extends Load {

    private static final double REFERENCE_KW = 60;  // the shape below is described for a 60 kW factory
    private static final double IDLE_KW = 10;

    public Factory(int id, String name, double ratedKw) { super(id, name, ratedKw); }

    @Override
    public double getDemand(int hour) {
        boolean shiftRunning = hour >= 6 && hour <= 21;
        return shiftRunning ? getRatedKw() : portion(IDLE_KW, REFERENCE_KW);
    }

    @Override
    public Priority getPriority() { return Priority.LOW; }

    @Override
    public String getType() { return "Factory"; }
}
