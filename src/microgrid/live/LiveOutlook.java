package microgrid.live;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import microgrid.core.Weather;

/**
 * A WeatherOutlook built from the real hourly forecast: each forecast hour
 * is turned into SUNNY / CLOUDY / STORMY by the WeatherMapper.
 *
 * The live handler creates one and SHARES it through outlook()/share(), because
 * the AI module is created separately and has no other way to reach it.
 */
public final class LiveOutlook implements WeatherOutlook {

    private static volatile WeatherOutlook shared = WeatherOutlook.NONE;

    private final WeatherSource source;

    LiveOutlook(WeatherSource source) {
        this.source = source;
    }

    /** The outlook the AI should use (NONE until the live module is started). */
    public static WeatherOutlook shared() {
        return shared;
    }

    static void share(WeatherOutlook outlook) {
        shared = outlook;
    }

    @Override
    public Optional<List<Weather>> nextHours() {
        try {
            List<Weather> hours = source.fetch().hourly().stream().map(WeatherMapper::map).toList();
            return hours.isEmpty() ? Optional.empty() : Optional.of(hours);
        } catch (IOException e) {
            return Optional.empty(); // no internet: the AI falls back to "weather stays the same"
        }
    }
}
