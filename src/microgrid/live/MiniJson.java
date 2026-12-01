package microgrid.live;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A very small JSON READER, just enough for the Open-Meteo reply.
 *
 * It turns JSON text into plain Java objects:
 *   JSON object -> Map, JSON array -> List, number -> Double,
 *   string -> String, true/false -> Boolean, null -> null.
 *
 * How it works ("recursive descent"): look at the next character to know
 * what comes next ('{' = object, '[' = array, '"' = string ...) and call
 * the method that reads exactly that thing. Objects and arrays call
 * readValue() again for their parts, so nesting works naturally.
 */
final class MiniJson {

    private final String text;
    private int pos;

    private MiniJson(String text) {
        this.text = text;
    }

    /** Reads a whole JSON document. Throws IllegalArgumentException if it is not valid JSON. */
    static Object parse(String text) {
        MiniJson reader = new MiniJson(text);
        Object value = reader.readValue();
        reader.skipSpaces();
        if (reader.pos != text.length()) throw reader.error("extra text after the JSON value");
        return value;
    }

    /** Walks into nested objects, e.g. at(root, "current", "cloud_cover"). */
    static Object at(Object root, String... keys) {
        Object node = root;
        for (String key : keys) {
            if (!(node instanceof Map<?, ?> map) || !map.containsKey(key)) {
                throw new IllegalArgumentException("JSON field missing: " + String.join(".", keys));
            }
            node = map.get(key);
        }
        return node;
    }

    static double number(Object node) {
        if (node instanceof Double d) return d;
        throw new IllegalArgumentException("JSON value is not a number: " + node);
    }

    static List<?> list(Object node) {
        if (node instanceof List<?> l) return l;
        throw new IllegalArgumentException("JSON value is not an array: " + node);
    }

    // ----- the reader itself -----

    private Object readValue() {
        skipSpaces();
        if (pos >= text.length()) throw error("unexpected end of text");
        char c = text.charAt(pos);
        if (c == '{') return readObject();
        if (c == '[') return readArray();
        if (c == '"') return readString();
        if (text.startsWith("true", pos))  { pos += 4; return Boolean.TRUE; }
        if (text.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
        if (text.startsWith("null", pos))  { pos += 4; return null; }
        return readNumber();
    }

    private Map<String, Object> readObject() {
        Map<String, Object> map = new LinkedHashMap<>();
        pos++; // skip '{'
        skipSpaces();
        if (peek() == '}') { pos++; return map; }
        while (true) {
            skipSpaces();
            String key = readString();
            skipSpaces();
            expect(':');
            map.put(key, readValue());
            skipSpaces();
            if (peek() == ',') { pos++; continue; }
            expect('}');
            return map;
        }
    }

    private List<Object> readArray() {
        List<Object> list = new ArrayList<>();
        pos++; // skip '['
        skipSpaces();
        if (peek() == ']') { pos++; return list; }
        while (true) {
            list.add(readValue());
            skipSpaces();
            if (peek() == ',') { pos++; continue; }
            expect(']');
            return list;
        }
    }

    private String readString() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (pos < text.length()) {
            char c = text.charAt(pos++);
            if (c == '"') return sb.toString();
            if (c != '\\') { sb.append(c); continue; }
            if (pos >= text.length()) break;
            char escaped = text.charAt(pos++);
            switch (escaped) {
                case 'n' -> sb.append('\n');
                case 't' -> sb.append('\t');
                case 'r' -> sb.append('\r');
                case 'b' -> sb.append('\b');
                case 'f' -> sb.append('\f');
                case 'u' -> {
                    if (pos + 4 > text.length()) throw error("bad \\u escape");
                    sb.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                    pos += 4;
                }
                default -> sb.append(escaped); // covers \" \\ and \/
            }
        }
        throw error("string is not closed");
    }

    private Double readNumber() {
        int start = pos;
        while (pos < text.length() && "+-0123456789.eE".indexOf(text.charAt(pos)) >= 0) pos++;
        if (start == pos) throw error("unexpected character '" + text.charAt(pos) + "'");
        try {
            return Double.valueOf(text.substring(start, pos));
        } catch (NumberFormatException e) {
            throw error("bad number");
        }
    }

    private void skipSpaces() {
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
    }

    private char peek() {
        return pos < text.length() ? text.charAt(pos) : '\0';
    }

    private void expect(char wanted) {
        if (peek() != wanted) throw error("expected '" + wanted + "'");
        pos++;
    }

    private IllegalArgumentException error(String what) {
        return new IllegalArgumentException("Bad JSON at position " + pos + ": " + what);
    }
}
