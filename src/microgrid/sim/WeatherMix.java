package microgrid.sim;

import java.util.random.RandomGenerator;

import microgrid.core.Weather;

/**
 * How often each kind of weather happens, plus a MARKOV CHAIN that produces a
 * realistic hour-by-hour weather sequence.
 *
 * Markov chain in simple words: the weather of the next hour depends only on the
 * weather of this hour. Real weather "sticks" (a cloudy hour is usually followed by
 * another cloudy hour), so each hour we KEEP the weather with probability
 * {@link #PERSISTENCE}; otherwise we draw a fresh weather from the mix. In the long
 * run the share of sunny / cloudy / stormy hours still matches the mix.
 */
public record WeatherMix(double sunny, double cloudy, double stormy) {

    /** Chance that the weather stays the same from one hour to the next (spells of about 10 h). */
    public static final double PERSISTENCE = 0.9;

    /** A typical year for the village when nothing else is given. */
    public static final WeatherMix TYPICAL = new WeatherMix(0.6, 0.3, 0.1);

    public WeatherMix {
        if (sunny < 0 || cloudy < 0 || stormy < 0) {
            throw new IllegalArgumentException("Weather shares cannot be negative.");
        }
        double total = sunny + cloudy + stormy;
        if (total <= 0) throw new IllegalArgumentException("At least one weather share must be above 0.");
        sunny /= total;                          // normalise so the shares add up to 1
        cloudy /= total;
        stormy /= total;
    }

    /** Draws a weather directly from the mix (ignores the current weather). */
    public Weather draw(RandomGenerator rng) {
        double u = rng.nextDouble();
        if (u < sunny) return Weather.SUNNY;
        if (u < sunny + cloudy) return Weather.CLOUDY;
        return Weather.STORMY;
    }

    /** One step of the Markov chain: the weather for the next hour. */
    public Weather next(Weather now, RandomGenerator rng) {
        if (probabilityOf(now) > 0 && rng.nextDouble() < PERSISTENCE) return now;
        return draw(rng);
    }

    private double probabilityOf(Weather w) {
        return switch (w) {
            case SUNNY -> sunny;
            case CLOUDY -> cloudy;
            case STORMY -> stormy;
        };
    }
}
