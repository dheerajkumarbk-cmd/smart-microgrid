package microgrid.ai;

import java.util.Random;

import microgrid.core.Weather;

/**
 * A MARKOV CHAIN for weather: the next hour's weather depends only on this hour's.
 * Real weather "sticks": a sunny hour is usually followed by another sunny hour.
 *
 * Each row below is "if now is X, the chances for the next hour":
 *                 SUNNY  CLOUDY  STORMY
 *   from SUNNY     0.90   0.08    0.02
 *   from CLOUDY    0.15   0.78    0.07
 *   from STORMY    0.10   0.30    0.60
 * Every row adds up to 1.
 */
final class WeatherChain {

    private static final double[][] NEXT = {
            {0.90, 0.08, 0.02},
            {0.15, 0.78, 0.07},
            {0.10, 0.30, 0.60},
    };

    private final Random random;
    private Weather current = Weather.SUNNY;

    WeatherChain(Random random) {
        this.random = random;
    }

    /** Moves one hour forward and returns the new weather. */
    Weather next() {
        double[] chances = NEXT[current.ordinal()];
        double roll = random.nextDouble();
        double runningTotal = 0;
        for (Weather w : Weather.values()) {
            runningTotal += chances[w.ordinal()];
            if (roll < runningTotal) {
                current = w;
                return w;
            }
        }
        return current; // only reached through rounding; keep the weather
    }
}
