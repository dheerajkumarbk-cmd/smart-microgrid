package microgrid.live;

import microgrid.core.Weather;

/**
 * Turns real measurements into one of our three simulation weathers.
 *
 * Rules (checked from top to bottom, the first match wins):
 *   1. STORMY  if wind is 30 km/h or more,
 *              or the sky is 90 % or more cloudy and (in daytime) less than 150 W/m2 of sun gets through.
 *   2. CLOUDY  if the sky is 50 % or more cloudy.
 *   3. SUNNY   otherwise (a clear sky; at night this simply means "clear").
 *
 * "Night" means less than 5 W/m2 of sunlight. At night there is no sun to measure,
 * so only cloud and wind are used.
 */
public final class WeatherMapper {

    static final double STORM_WIND_KMH = 30;
    static final double OVERCAST_CLOUD_PCT = 90;
    static final double DIM_SUN_WM2 = 150;
    static final double CLOUDY_CLOUD_PCT = 50;
    static final double NIGHT_SUN_WM2 = 5;

    private WeatherMapper() { } // only static methods

    public static Weather map(WeatherReading r) {
        boolean night = r.solarWm2() < NIGHT_SUN_WM2;
        boolean overcast = r.cloudCoverPct() >= OVERCAST_CLOUD_PCT
                && (night || r.solarWm2() < DIM_SUN_WM2);

        if (r.windKmh() >= STORM_WIND_KMH || overcast) return Weather.STORMY;
        if (r.cloudCoverPct() >= CLOUDY_CLOUD_PCT) return Weather.CLOUDY;
        return Weather.SUNNY;
    }
}
