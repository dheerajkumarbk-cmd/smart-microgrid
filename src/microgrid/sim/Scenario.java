package microgrid.sim;

import java.util.SplittableRandom;

import microgrid.core.Weather;

/**
 * ONE random "possible future" for the village: the weather of every hour, how much
 * each building's demand is above or below normal, and which equipment is broken when.
 *
 * A scenario only holds the random INPUTS. The same scenario is replayed with the
 * smart and the baseline controller (and with every design the optimiser tries).
 * This is called "common random numbers": both sides face exactly the same bad
 * luck, so the difference we measure comes from the decisions, not from chance.
 */
public final class Scenario {

    private static final int MIN_OUTAGE_HOURS = 2;
    private static final int MAX_OUTAGE_HOURS = 6;

    private final Weather[] weather;            // [hour index]
    private final double[][] demandFactor;      // [hour index][building], 1.0 = normal demand
    private final boolean[][] down;             // [equipment][hour index], true = broken

    private Scenario(Weather[] weather, double[][] demandFactor, boolean[][] down) {
        this.weather = weather;
        this.demandFactor = demandFactor;
        this.down = down;
    }

    /**
     * Creates scenario number {@code index} of a study. Each scenario gets its own
     * random generator made from (seed, index), so results are REPRODUCIBLE and do not
     * depend on which thread runs which scenario.
     */
    public static Scenario generate(GridModel model, ScenarioSettings settings, int index) {
        SplittableRandom rng = new SplittableRandom(mix(settings.seed(), index));
        int hours = settings.hours();
        int buildings = model.buildings().size();

        // 1. Weather: a Markov chain that starts from today's weather.
        Weather[] weather = new Weather[hours];
        Weather now = model.startWeather();
        for (int t = 0; t < hours; t++) {
            now = settings.weather().next(now, rng);
            weather[t] = now;
        }

        // 2. Demand noise: normal demand x (1 + a bell-curve random number).
        double sigma = settings.demandNoisePct() / 100.0;
        double[][] factor = new double[hours][buildings];
        for (int t = 0; t < hours; t++) {
            for (int b = 0; b < buildings; b++) {
                factor[t][b] = sigma == 0 ? 1.0 : Math.max(0, 1 + sigma * rng.nextGaussian());
            }
        }

        // 3. Breakdowns: each day, each piece of equipment may fail for 2-6 hours.
        boolean[][] down = new boolean[Equipment.values().length][hours];
        double failChance = settings.failureRatePct() / 100.0;
        for (int day = 0; day < settings.days(); day++) {
            for (Equipment e : Equipment.values()) {
                if (failChance == 0 || rng.nextDouble() >= failChance) continue;
                int start = day * 24 + rng.nextInt(24);
                int length = rng.nextInt(MIN_OUTAGE_HOURS, MAX_OUTAGE_HOURS + 1);
                for (int t = start; t < Math.min(hours, start + length); t++) down[e.ordinal()][t] = true;
            }
        }
        return new Scenario(weather, factor, down);
    }

    /** Spreads (seed, index) into a well-mixed 64-bit number for the random generator. */
    private static long mix(long seed, int index) {
        long z = seed * 0x9E3779B97F4A7C15L + index;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public int hours()                              { return weather.length; }
    public Weather weatherAt(int t)                 { return weather[t]; }
    public double demandFactor(int t, int building) { return demandFactor[t][building]; }
    public boolean isDown(Equipment e, int t)       { return down[e.ordinal()][t]; }
}
