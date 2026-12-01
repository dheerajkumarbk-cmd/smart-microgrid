package microgrid.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import microgrid.core.Json;

/**
 * The whole 12-hour forecast (immutable).
 *
 * @param fromHour      the current hour; points start at the hour after it
 * @param weatherSource "live" (real hourly forecast) or "persistence" (assume today's weather stays)
 */
public record Forecast(int fromHour, String weatherSource, TrainedModels models, List<ForecastPoint> points) {

    public Forecast {
        points = List.copyOf(points);
    }

    /** First hour with a shortage, if any. */
    public Optional<ForecastPoint> firstShortage() {
        return points.stream().filter(p -> p.shortage() > 0).findFirst();
    }

    public String toJson() {
        List<String> items = new ArrayList<>();
        for (ForecastPoint p : points) items.add(p.toJson());
        return "{"
                + Json.field("fromHour", fromHour) + ","
                + Json.field("horizon", points.size()) + ","
                + Json.field("weatherSource", weatherSource) + ","
                + "\"model\":" + models.toJson() + ","
                + "\"points\":" + Json.array(items)
                + "}";
    }
}
