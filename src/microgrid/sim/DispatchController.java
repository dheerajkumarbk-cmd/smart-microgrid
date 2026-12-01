package microgrid.sim;

import java.util.List;

import microgrid.core.Weather;

/**
 * STRATEGY PATTERN: the "operator" that makes the two decisions of every hour.
 * The simulator does the physics (how much the sun gives, how the battery fills);
 * a DispatchController only decides. Swapping the controller swaps the behaviour,
 * so the same scenarios can compare a smart operator with a naive one.
 */
public interface DispatchController {

    /** Short name shown in reports, e.g. "Smart". */
    String name();

    /**
     * STEP 2: which buildings get power this hour.
     *
     * @param buildings   the connected buildings
     * @param demandKw    what each building needs this hour (same order as buildings)
     * @param availableKw total power all working sources can give this hour
     * @return true at index i if building i is powered
     */
    boolean[] chooseServed(List<BuildingProfile> buildings, double[] demandKw, double availableKw);

    /**
     * STEP 3: how much each source gives to cover the powered buildings.
     *
     * @return kW per source, in the same order as hour.sources()
     */
    double[] dispatch(HourView hour, double neededKw);

    /**
     * What a controller may look at when it splits the load between sources.
     *
     * @param availableKw what each source can give this hour (0 when it is broken)
     * @param hourOfDay   0..23
     * @param weather     the weather of this hour
     * @param buildings   the connected buildings (their normal daily demand is known in advance)
     */
    record HourView(List<PlantSource> sources, double[] availableKw, int hourOfDay, Weather weather,
                    List<BuildingProfile> buildings) { }

    /**
     * Helper for controllers: take power from the sources in the given order, each
     * up to its limit, until the need is covered. Adds to (and returns) give.
     */
    static double fill(int[] order, double[] limitKw, double neededKw, double[] give) {
        double remaining = neededKw;
        for (int i : order) {
            double take = Math.max(0, Math.min(remaining, limitKw[i] - give[i]));
            give[i] += take;
            remaining -= take;
        }
        return remaining;
    }
}
