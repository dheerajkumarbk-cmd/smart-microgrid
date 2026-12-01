package microgrid.live;

import java.io.IOException;
import java.time.Duration;
import java.time.temporal.ChronoUnit;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import microgrid.core.Json;
import microgrid.core.Weather;
import microgrid.grid.Microgrid;
import microgrid.notify.Notifier;

/**
 * Web handler for /api/live/... (real weather and energy prices).
 *
 *   GET  /api/live/weather                   real weather now + what it means for the grid
 *   POST /api/live/mode?enabled=true|false   make the grid follow the real weather (or stop)
 *   GET  /api/live/prices                    diesel and grid prices
 *
 * If the internet is down we still answer HTTP 200 with "available": false,
 * so the dashboard can show a friendly message instead of breaking.
 */
public class LiveApiHandler implements HttpHandler {

    private static final Duration CACHE_TIME = Duration.ofMinutes(10);

    private final Microgrid grid;
    private final Notifier notifier;
    private final Location location;
    private final WeatherSource weather;
    private final PriceService prices;

    public LiveApiHandler(Microgrid grid, Notifier notifier, String placeName, double latitude, double longitude) {
        this(grid, notifier, new Location(placeName, latitude, longitude),
                new OpenMeteoClient(latitude, longitude), new PriceService());
    }

    /** DEPENDENCY INJECTION: tests can pass a different weather source or price file. */
    public LiveApiHandler(Microgrid grid, Notifier notifier, Location location,
                          WeatherSource source, PriceService prices) {
        this.grid = grid;
        this.notifier = notifier;
        this.location = location;
        this.weather = new CachedWeatherSource(source, CACHE_TIME);
        this.prices = prices;
        LiveOutlook.share(new LiveOutlook(this.weather)); // lets the AI use the hourly forecast
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath().replaceAll("/+$", "");
        String method = ex.getRequestMethod();
        try {
            switch (path) {
                case "/api/live/weather" -> {
                    if (!method.equals("GET")) { JsonReply.methodNotAllowed(ex, "GET"); return; }
                    JsonReply.send(ex, 200, weatherJson());
                }
                case "/api/live/mode" -> {
                    if (!method.equals("POST")) { JsonReply.methodNotAllowed(ex, "POST"); return; }
                    Boolean enabled = parseEnabled(ex.getRequestURI().getRawQuery());
                    if (enabled == null) {
                        JsonReply.error(ex, 400, "Add ?enabled=true or ?enabled=false");
                        return;
                    }
                    JsonReply.send(ex, 200, enabled ? enableLiveMode() : disableLiveMode());
                }
                case "/api/live/prices" -> {
                    if (!method.equals("GET")) { JsonReply.methodNotAllowed(ex, "GET"); return; }
                    JsonReply.send(ex, 200, pricesJson());
                }
                default -> JsonReply.error(ex, 404, "Unknown live-data address: " + path);
            }
        } catch (RuntimeException e) {
            JsonReply.error(ex, 500, "Live data error: " + e.getMessage());
        }
    }

    // ----- actions -----

    private String enableLiveMode() {
        LiveWeather now;
        try {
            now = weather.fetch();
        } catch (IOException e) {
            grid.setWeatherProvider(null); // stay in manual mode
            String reason = reason(e);
            notifier.notify(Notifier.Level.WARN, "Live weather failed",
                    "Could not get real weather for " + location.name() + ": " + reason
                            + ". The grid stays on manual weather.", grid.getHour());
            return failureJson(reason);
        }
        grid.setWeatherProvider(this::liveWeatherOrNull);
        WeatherReading r = now.current();
        notifier.notify(Notifier.Level.INFO, "Live weather connected", String.format(
                "Weather now follows Open-Meteo for %s: %.0f%% cloud, %.0f km/h wind, %.0f W/m2 sun, so %s.",
                location.name(), r.cloudCoverPct(), r.windKmh(), r.solarWm2(),
                WeatherMapper.map(r).getLabel()), grid.getHour());
        return weatherJson(now);
    }

    private String disableLiveMode() {
        grid.setWeatherProvider(null);
        notifier.notify(Notifier.Level.INFO, "Live weather off",
                "The weather is set by hand again.", grid.getHour());
        return weatherJson();
    }

    /** Given to the grid in live mode: called every simulated hour. null = keep the old weather. */
    private Weather liveWeatherOrNull() {
        try {
            return WeatherMapper.map(weather.fetch().current());
        } catch (IOException e) {
            return null;
        }
    }

    /** Reads "enabled=true" or "enabled=false" from the query string; null if missing or wrong. */
    private static Boolean parseEnabled(String query) {
        if (query == null) return null;
        for (String part : query.split("&")) {
            if (part.equals("enabled=true")) return Boolean.TRUE;
            if (part.equals("enabled=false")) return Boolean.FALSE;
        }
        return null;
    }

    // ----- JSON -----

    private String weatherJson() {
        try {
            return weatherJson(weather.fetch());
        } catch (IOException e) {
            return failureJson(reason(e));
        }
    }

    private String weatherJson(LiveWeather w) {
        WeatherReading r = w.current();
        return "{"
                + Json.field("available", true) + ","
                + Json.field("source", "Open-Meteo") + ","
                + "\"location\":{"
                + Json.field("name", location.name()) + ","
                + Json.field("lat", location.latitude()) + ","
                + Json.field("lon", location.longitude()) + "},"
                + Json.field("temperatureC", w.temperatureC()) + ","
                + Json.field("cloudCoverPct", r.cloudCoverPct()) + ","
                + Json.field("windKmh", r.windKmh()) + ","
                + Json.field("solarWm2", r.solarWm2()) + ","
                + Json.field("mappedWeather", WeatherMapper.map(r).name()) + ","
                + Json.field("fetchedAt", w.fetchedAt().truncatedTo(ChronoUnit.SECONDS).toString()) + ","
                + Json.field("liveMode", grid.isLiveMode())
                + "}";
    }

    private String failureJson(String reason) {
        return "{"
                + Json.field("available", false) + ","
                + Json.field("error", JsonReply.oneLine(reason)) + ","
                + Json.field("liveMode", grid.isLiveMode())
                + "}";
    }

    private String pricesJson() {
        Prices p = prices.current();
        return "{"
                + Json.field("dieselRsPerLitre", p.dieselRsPerLitre()) + ","
                + Json.field("dieselRsPerKwh", p.dieselRsPerKwh()) + ","
                + Json.field("gridTariffRsPerKwh", p.gridTariffRsPerKwh()) + ","
                + Json.field("kwhPerLitre", p.kwhPerLitre()) + ","
                + Json.field("source", "Configured values (no free live price API)") + ","
                + Json.field("note", p.note()) + ","
                + Json.field("asOf", p.asOf())
                + "}";
    }

    /** A short, readable reason for a failed download (some Java errors have no message). */
    private static String reason(IOException e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            return "network error (" + e.getClass().getSimpleName() + ")";
        }
        return message;
    }
}
