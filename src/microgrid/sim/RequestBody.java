package microgrid.sim;

import java.util.List;
import java.util.Map;

/**
 * A parsed JSON request body with friendly, typed getters.
 * Every getter takes a default for a missing field, and throws
 * IllegalArgumentException with a plain-English message for a wrong one
 * (the handler turns that into HTTP 400).
 */
public final class RequestBody {

    private final Map<String, Object> fields;

    private RequestBody(Map<String, Object> fields) {
        this.fields = fields;
    }

    public static RequestBody parse(String json) {
        return new RequestBody(JsonReader.parseObject(json));
    }

    public boolean has(String key) {
        return fields.get(key) != null;
    }

    /** A number that must lie between min and max. */
    public double number(String key, double fallback, double min, double max) {
        Object v = fields.get(key);
        if (v == null) return fallback;
        if (!(v instanceof Double d) || d.isNaN() || d.isInfinite()) {
            throw new IllegalArgumentException("\"" + key + "\" must be a number.");
        }
        if (d < min || d > max) {
            throw new IllegalArgumentException(String.format("\"%s\" must be between %s and %s.",
                    key, plain(min), plain(max)));
        }
        return d;
    }

    /** A whole number that is quietly limited to min..max (for "how much work" settings). */
    public int clampedInt(String key, int fallback, int min, int max) {
        double d = number(key, fallback, -Double.MAX_VALUE, Double.MAX_VALUE);
        return (int) Math.max(min, Math.min(max, Math.round(d)));
    }

    /** A seed for the random numbers (any whole number). */
    public long seed(String key, long fallback) {
        return Math.round(number(key, fallback, -9.0e15, 9.0e15));
    }

    public boolean flag(String key, boolean fallback) {
        Object v = fields.get(key);
        if (v == null) return fallback;
        if (!(v instanceof Boolean b)) throw new IllegalArgumentException("\"" + key + "\" must be true or false.");
        return b;
    }

    public String text(String key, String fallback) {
        Object v = fields.get(key);
        if (v == null) return fallback;
        if (!(v instanceof String s)) throw new IllegalArgumentException("\"" + key + "\" must be text.");
        return s;
    }

    /** A [min, max] pair inside 0..limit. */
    public DesignSpace.Range range(String key, double defaultMin, double defaultMax, double limit, double step) {
        Object v = fields.get(key);
        if (v == null) return new DesignSpace.Range(defaultMin, defaultMax, step);
        if (!(v instanceof List<?> list) || list.size() != 2
                || !(list.get(0) instanceof Double lo) || !(list.get(1) instanceof Double hi)) {
            throw new IllegalArgumentException("\"" + key + "\" must be two numbers like [0, 400].");
        }
        if (lo < 0 || hi < lo || hi > limit) {
            throw new IllegalArgumentException(String.format("\"%s\" must have 0 <= min <= max <= %s.", key, plain(limit)));
        }
        return new DesignSpace.Range(lo, hi, step);
    }

    /** A nested object, or an empty body when it is missing. */
    public RequestBody object(String key) {
        Object v = fields.get(key);
        if (v == null) return new RequestBody(Map.of());
        if (!(v instanceof Map<?, ?> map)) throw new IllegalArgumentException("\"" + key + "\" must be an object.");
        return new RequestBody(JsonReader.asObject(map));
    }

    private static String plain(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
