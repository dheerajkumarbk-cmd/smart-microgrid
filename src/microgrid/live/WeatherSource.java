package microgrid.live;

import java.io.IOException;

/**
 * INTERFACE: anything that can tell us the real weather.
 * OpenMeteoClient asks the internet; CachedWeatherSource wraps another
 * source and remembers its answer. The rest of the code only knows this
 * interface, so a different weather service can be plugged in later.
 */
public interface WeatherSource {

    /** @throws IOException when the weather cannot be fetched (no internet, bad reply ...) */
    LiveWeather fetch() throws IOException;
}
