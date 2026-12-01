package microgrid.ai;

import java.util.function.ToDoubleFunction;

import microgrid.core.Weather;

/**
 * Turns (hour, weather) into the list of numbers (FEATURES) the model learns from.
 *
 * 1. BIAS: always 1 (lets the model learn an average level). It is feature 0,
 *    as RidgeRegression expects.
 *
 * 2. SIN AND COS OF THE HOUR (smooth shape of the day):
 *    The day is a circle: 23:00 is next to 00:00, but the plain numbers 23 and 0 are far apart.
 *    Putting the hour on a circle with  sin(2*pi*h/24)  and  cos(2*pi*h/24)  fixes that.
 *    The 2nd and 3rd "harmonics" (2 and 3 times faster waves) let the model draw a
 *    more detailed day shape, like the evening peak (the Fourier series idea).
 *
 * 3. HOUR SWITCHES (sharp steps): 24 features, one per hour, the one for this hour is 1.
 *    Buildings switch at exact times (a factory shift starts at 06:00 sharp) and smooth
 *    waves cannot draw a sharp step. The switches learn these small corrections;
 *    ridge keeps them small unless the data really needs them.
 *
 * 4. WEATHER ONE-HOT: a weather is a category, not a number, so it becomes three 0/1
 *    switches: SUNNY = [1,0,0], CLOUDY = [0,1,0], STORMY = [0,0,1].
 *
 * 5. WEATHER-SCALED DAY SHAPE (only for solar and wind):
 *    Weather does not ADD to solar power, it MULTIPLIES it: clouds cut noon output a lot
 *    but change nothing at midnight. So we repeat features 2 and 3 multiplied by how
 *    sunny (or windy) the weather is (Weather.getSunFactor / getWindFactor).
 *    Then "shape of the day x strength of the weather" is just one more straight-line term.
 */
public final class FeatureBuilder {

    private static final int HARMONICS = 3;
    private static final int SHAPE_SIZE = 2 * HARMONICS + 24;

    /** null = the day shape is not scaled by the weather (used for demand). */
    private final ToDoubleFunction<Weather> weatherStrength;

    private FeatureBuilder(ToDoubleFunction<Weather> weatherStrength) {
        this.weatherStrength = weatherStrength;
    }

    /** Buildings use power by the clock; weather only enters as the one-hot switches. */
    public static FeatureBuilder forDemand() { return new FeatureBuilder(null); }

    /** Solar output = day shape scaled by how sunny it is. */
    public static FeatureBuilder forSolar()  { return new FeatureBuilder(Weather::getSunFactor); }

    /** Wind output = day shape scaled by how windy it is. */
    public static FeatureBuilder forWind()   { return new FeatureBuilder(Weather::getWindFactor); }

    public double[] build(int hour, Weather weather) {
        double[] shape = dayShape(hour);
        double[] f = new double[size()];
        int i = 0;
        f[i++] = 1.0;                                                       // 1. bias
        for (double v : shape) f[i++] = v;                                  // 2 + 3. day shape
        for (Weather w : Weather.values()) f[i++] = w == weather ? 1 : 0;   // 4. weather one-hot
        if (weatherStrength != null) {
            double strength = weatherStrength.applyAsDouble(weather);
            for (double v : shape) f[i++] = v * strength;                   // 5. scaled day shape
        }
        return f;
    }

    /** How many features build() returns. */
    public int size() {
        int base = 1 + SHAPE_SIZE + Weather.values().length;
        return weatherStrength == null ? base : base + SHAPE_SIZE;
    }

    /** sin/cos waves (3 harmonics) followed by the 24 hour switches. */
    private static double[] dayShape(int hour) {
        double[] shape = new double[SHAPE_SIZE];
        for (int k = 1; k <= HARMONICS; k++) {
            double angle = 2 * Math.PI * k * hour / 24.0;
            shape[2 * (k - 1)] = Math.sin(angle);
            shape[2 * (k - 1) + 1] = Math.cos(angle);
        }
        shape[2 * HARMONICS + hour] = 1;
        return shape;
    }
}
