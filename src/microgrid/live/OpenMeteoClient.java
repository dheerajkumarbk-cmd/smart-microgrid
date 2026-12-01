package microgrid.live;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Gets real weather from Open-Meteo (https://open-meteo.com), a free weather
 * service that needs no account or API key.
 *
 * PRIVACY: the only thing we send is the village's latitude and longitude.
 */
public final class OpenMeteoClient implements WeatherSource {

    public static final String DEFAULT_URL = "https://api.open-meteo.com/v1/forecast";
    private static final Duration TIMEOUT = Duration.ofSeconds(6);
    private static final int FORECAST_HOURS = 12;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final URI requestUri;

    public OpenMeteoClient(double latitude, double longitude) {
        this(DEFAULT_URL, latitude, longitude);
    }

    /** @param baseUrl address of the forecast service (tests can point it somewhere else) */
    public OpenMeteoClient(String baseUrl, double latitude, double longitude) {
        this.requestUri = URI.create(String.format(Locale.US,
                "%s?latitude=%.4f&longitude=%.4f"
                        + "&current=temperature_2m,cloud_cover,wind_speed_10m,shortwave_radiation"
                        + "&hourly=cloud_cover,wind_speed_10m,shortwave_radiation"
                        + "&forecast_hours=%d&timezone=auto",
                baseUrl, latitude, longitude, FORECAST_HOURS));
    }

    @Override
    public LiveWeather fetch() throws IOException {
        HttpRequest request = HttpRequest.newBuilder(requestUri).timeout(TIMEOUT).GET().build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("weather request was interrupted", e);
        }
        if (response.statusCode() != 200) {
            throw new IOException("Open-Meteo replied with HTTP " + response.statusCode());
        }
        try {
            return read(MiniJson.parse(response.body()));
        } catch (IllegalArgumentException e) {
            throw new IOException("Open-Meteo sent an unexpected reply (" + e.getMessage() + ")", e);
        }
    }

    /** Picks the numbers we need out of the parsed JSON reply. */
    private static LiveWeather read(Object json) {
        Object now = MiniJson.at(json, "current");
        WeatherReading current = new WeatherReading(
                MiniJson.number(MiniJson.at(now, "cloud_cover")),
                MiniJson.number(MiniJson.at(now, "wind_speed_10m")),
                MiniJson.number(MiniJson.at(now, "shortwave_radiation")));

        List<?> clouds = MiniJson.list(MiniJson.at(json, "hourly", "cloud_cover"));
        List<?> winds = MiniJson.list(MiniJson.at(json, "hourly", "wind_speed_10m"));
        List<?> suns = MiniJson.list(MiniJson.at(json, "hourly", "shortwave_radiation"));
        int hours = Math.min(clouds.size(), Math.min(winds.size(), suns.size()));
        List<WeatherReading> hourly = new ArrayList<>();
        for (int i = 0; i < hours; i++) {
            hourly.add(new WeatherReading(MiniJson.number(clouds.get(i)),
                    MiniJson.number(winds.get(i)), MiniJson.number(suns.get(i))));
        }
        double temperature = MiniJson.number(MiniJson.at(now, "temperature_2m"));
        return new LiveWeather(temperature, current, hourly, Instant.now());
    }
}
