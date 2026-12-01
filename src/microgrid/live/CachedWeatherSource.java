package microgrid.live;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

/**
 * DECORATOR pattern: wraps another WeatherSource and remembers its last answer
 * for a while, so we do not call the internet on every click or every hour.
 * Weather does not change much in 10 minutes, and this is polite to the free service.
 *
 * Thread-safe: fetch() is synchronized, so two web requests at the same moment
 * cause only one real download.
 */
public final class CachedWeatherSource implements WeatherSource {

    private final WeatherSource inner;
    private final Duration keepFor;
    private LiveWeather cached;

    public CachedWeatherSource(WeatherSource inner, Duration keepFor) {
        this.inner = inner;
        this.keepFor = keepFor;
    }

    @Override
    public synchronized LiveWeather fetch() throws IOException {
        boolean fresh = cached != null
                && cached.fetchedAt().plus(keepFor).isAfter(Instant.now());
        if (!fresh) cached = inner.fetch(); // on failure the exception goes up and the old value stays
        return cached;
    }
}
