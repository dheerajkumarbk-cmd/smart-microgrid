package microgrid.core;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * BUILDER pattern: creates one JSON object step by step.
 *
 *   String json = new JsonBuilder().add("id", 7).add("name", "School").build();
 *
 * Each add(...) returns the same builder, so calls can be chained.
 * All escaping is done by the Json helper class.
 */
public final class JsonBuilder {

    private static final DateTimeFormatter ISO_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final List<String> fields = new ArrayList<>();

    public JsonBuilder add(String key, String value)  { fields.add(Json.field(key, value)); return this; }
    public JsonBuilder add(String key, double value)  { fields.add(Json.field(key, value)); return this; }
    public JsonBuilder add(String key, int value)     { fields.add(Json.field(key, value)); return this; }
    public JsonBuilder add(String key, boolean value) { fields.add(Json.field(key, value)); return this; }

    /** Adds a date-time as text like "2026-11-25T14:30:00" (or null). */
    public JsonBuilder add(String key, LocalDateTime time) {
        return addRaw(key, time == null ? "null" : Json.str(time.format(ISO_SECONDS)));
    }

    /** Adds a value that is already JSON text (a nested object, an array or null). */
    public JsonBuilder addRaw(String key, String json) {
        fields.add(Json.str(key) + ":" + json);
        return this;
    }

    public String build() {
        return "{" + String.join(",", fields) + "}";
    }
}
