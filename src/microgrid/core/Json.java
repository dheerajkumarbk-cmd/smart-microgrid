package microgrid.core;

import java.util.List;
import java.util.Locale;

/** Tiny helper to build JSON text that is sent to the web dashboard. */
public final class Json {

    private Json() { } // utility class: no objects needed

    /**
     * Turns a Java string into a JSON string literal.
     * Quotes, backslashes and control characters are ESCAPED, so text typed by a
     * user (for example a building name) can never break the JSON we send.
     * The characters < > & are escaped too, so the text is also safe inside HTML.
     */
    public static String str(String s) {
        if (s == null) return "null";
        StringBuilder out = new StringBuilder(s.length() + 2).append('"');
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"'  -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '<', '>', '&' -> out.append(String.format("\\u%04x", (int) c));
                default -> {
                    if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
                    else out.append(c);
                }
            }
        }
        return out.append('"').toString();
    }

    public static String num(double d) {
        return String.format(Locale.US, "%.2f", d);
    }

    public static String field(String key, String value)  { return str(key) + ":" + str(value); }
    public static String field(String key, double value)  { return str(key) + ":" + num(value); }
    public static String field(String key, int value)     { return str(key) + ":" + value; }
    public static String field(String key, boolean value) { return str(key) + ":" + value; }

    public static String array(List<String> jsonItems) {
        return "[" + String.join(",", jsonItems) + "]";
    }

    /** Builds the standard error body {"error": "..."}. */
    public static String error(String message) {
        return "{" + field("error", message) + "}";
    }
}
