package microgrid.live;

import java.time.Instant;
import java.util.List;

/**
 * Everything one call to the weather service gives us (immutable).
 *
 * @param temperatureC air temperature right now, degrees Celsius
 * @param current      the weather right now
 * @param hourly       forecast for the coming hours, first item = the current hour
 * @param fetchedAt    when we downloaded it
 */
public record LiveWeather(double temperatureC, WeatherReading current,
                          List<WeatherReading> hourly, Instant fetchedAt) {

    public LiveWeather {
        hourly = List.copyOf(hourly); // nobody can change the list later
    }
}
