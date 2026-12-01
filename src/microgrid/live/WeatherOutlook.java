package microgrid.live;

import java.util.List;
import java.util.Optional;

import microgrid.core.Weather;

/**
 * INTERFACE: "what will the weather be in the coming hours?"
 * The AI forecaster only knows this small interface, not HTTP or Open-Meteo,
 * so it does not care where the answer comes from.
 */
public interface WeatherOutlook {

    /** Used when no live weather is connected: it never knows anything. */
    WeatherOutlook NONE = Optional::empty;

    /**
     * @return weather for the next hours (first item = the coming hour),
     *         or empty if it is not known right now
     */
    Optional<List<Weather>> nextHours();
}
