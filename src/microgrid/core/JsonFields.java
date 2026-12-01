package microgrid.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Safe, typed access to the fields of a parsed JSON object.
 * Instead of casting Map values by hand everywhere, callers ask for
 * text("name") or wholeNumber("x") and get a clear error message
 * (IllegalArgumentException) when a field is missing or has the wrong type.
 */
public final class JsonFields {

    private final Map<String, Object> map;
    private final String where;   // e.g. "road 2", used in error messages

    public JsonFields(Map<String, Object> map, String where) {
        this.map = map;
        this.where = where;
    }

    /** Parses JSON text that must be an object. */
    public static JsonFields parse(String jsonText, String where) {
        return new JsonFields(JsonParser.parseObject(jsonText), where);
    }

    public boolean has(String key) {
        return map.get(key) != null;
    }

    public String text(String key) {
        Object v = require(key);
        if (!(v instanceof String s)) throw problem("'" + key + "' must be text");
        return s;
    }

    /** Text or null when the field is missing. */
    public String optionalText(String key) {
        return has(key) ? text(key) : null;
    }

    public double number(String key) {
        Object v = require(key);
        if (!(v instanceof Double d) || d.isNaN() || d.isInfinite()) throw problem("'" + key + "' must be a number");
        return d;
    }

    public int wholeNumber(String key) {
        double d = number(key);
        if (d != Math.rint(d) || Math.abs(d) > 1_000_000) throw problem("'" + key + "' must be a whole number");
        return (int) d;
    }

    public JsonFields object(String key) {
        return new JsonFields(JsonParser.asObject(require(key), "'" + key + "'"), key);
    }

    /** A list of objects, each wrapped as JsonFields ("roads 1", "roads 2", ...). */
    public List<JsonFields> objects(String key) {
        List<JsonFields> list = new ArrayList<>();
        int index = 1;
        for (Object item : JsonParser.asArray(require(key), "'" + key + "'")) {
            String itemName = key + " " + index++;
            list.add(new JsonFields(JsonParser.asObject(item, itemName), itemName));
        }
        return list;
    }

    private Object require(String key) {
        Object v = map.get(key);
        if (v == null) throw problem("'" + key + "' is missing");
        return v;
    }

    private IllegalArgumentException problem(String message) {
        return new IllegalArgumentException(where == null || where.isEmpty() ? message : where + ": " + message);
    }
}
