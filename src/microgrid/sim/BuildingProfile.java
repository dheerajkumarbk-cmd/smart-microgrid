package microgrid.sim;

import microgrid.core.Priority;

/**
 * A frozen copy of one connected building: its name, its priority and how much
 * power it needs at each hour of the day (index 0..23).
 * A RECORD, so it is an immutable value object.
 */
public record BuildingProfile(String name, Priority priority, double[] hourlyKw) {

    public BuildingProfile {
        if (hourlyKw.length != 24) throw new IllegalArgumentException("A day profile needs 24 values");
        hourlyKw = hourlyKw.clone();          // defensive copy: nobody outside can change it
    }

    /** Demand in kW at an hour of the day (0..23). */
    public double demandAt(int hourOfDay) {
        return hourlyKw[hourOfDay];
    }

    public boolean isCritical() {
        return priority == Priority.CRITICAL;
    }

    @Override
    public double[] hourlyKw() {
        return hourlyKw.clone();
    }
}
