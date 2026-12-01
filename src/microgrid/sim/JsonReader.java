package microgrid.sim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A very small JSON reader, used by the simulation lab and the assistant to read
 * request bodies and the Gemini reply.
 *
 * It turns JSON text into plain Java objects:
 *   object -> Map<String, Object>, array -> List<Object>, string -> String,
 *   number -> Double, true/false -> Boolean, null -> null.
 *
 * How it works ("recursive descent"): readValue() looks at the next character and
 * calls readObject(), readArray(), readString() or readNumber(). Those call
 * readValue() again for the values inside them, so nesting is handled naturally.
 * Bad input throws IllegalArgumentException with a plain-English message.
 */
public final class JsonReader {

    private static final int MAX_DEPTH = 64;   // protects against very deep nesting

    private final String text;
    private int pos;

    private JsonReader(String text) {
        this.text = text;
    }

    /** Parses a complete JSON document. */
    public static Object parse(String text) {
        JsonReader reader = new JsonReader(text == null ? "" : text);
        reader.skipSpaces();
        Object value = reader.readValue(0);
        reader.skipSpaces();
        if (reader.pos != reader.text.length()) {
            throw reader.fail("unexpected text after the end");
        }
        return value;
    }

    /** Parses a request body that must be a JSON object. An empty body counts as {}. */
    public static Map<String, Object> parseObject(String text) {
        if (text == null || text.isBlank()) return Map.of();
        Object value = parse(text);
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("The request body must be a JSON object like {\"runs\": 500}.");
        }
        return asObject(map);
    }

    /** Safe cast of a parsed object (the reader only ever creates String keys). */
    public static Map<String, Object> asObject(Map<?, ?> map) {
        Map<String, Object> out = new LinkedHashMap<>();
        map.forEach((k, v) -> out.put(String.valueOf(k), v));
        return out;
    }

    private Object readValue(int depth) {
        if (depth > MAX_DEPTH) throw fail("too deeply nested");
        if (pos >= text.length()) throw fail("unexpected end of the text");
        char c = text.charAt(pos);
        return switch (c) {
            case '{' -> readObject(depth);
            case '[' -> readArray(depth);
            case '"' -> readString();
            case 't' -> readWord("true", Boolean.TRUE);
            case 'f' -> readWord("false", Boolean.FALSE);
            case 'n' -> readWord("null", null);
            default -> {
                if (c == '-' || (c >= '0' && c <= '9')) yield readNumber();
                throw fail("unexpected character '" + c + "'");
            }
        };
    }

    private Map<String, Object> readObject(int depth) {
        Map<String, Object> map = new LinkedHashMap<>();
        pos++;                                   // skip '{'
        skipSpaces();
        if (peek() == '}') { pos++; return map; }
        while (true) {
            skipSpaces();
            if (peek() != '"') throw fail("expected a quoted key");
            String key = readString();
            skipSpaces();
            expect(':');
            skipSpaces();
            map.put(key, readValue(depth + 1));
            skipSpaces();
            char c = next();
            if (c == '}') return map;
            if (c != ',') throw fail("expected ',' or '}'");
        }
    }

    private List<Object> readArray(int depth) {
        List<Object> list = new ArrayList<>();
        pos++;                                   // skip '['
        skipSpaces();
        if (peek() == ']') { pos++; return list; }
        while (true) {
            skipSpaces();
            list.add(readValue(depth + 1));
            skipSpaces();
            char c = next();
            if (c == ']') return list;
            if (c != ',') throw fail("expected ',' or ']'");
        }
    }

    private String readString() {
        pos++;                                   // skip the opening quote
        StringBuilder out = new StringBuilder();
        while (true) {
            char c = next();
            if (c == '"') return out.toString();
            if (c != '\\') { out.append(c); continue; }
            char e = next();
            switch (e) {
                case '"', '\\', '/' -> out.append(e);
                case 'n' -> out.append('\n');
                case 't' -> out.append('\t');
                case 'r' -> out.append('\r');
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'u' -> {
                    if (pos + 4 > text.length()) throw fail("bad \\u escape");
                    try {
                        out.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                    } catch (NumberFormatException ex) {
                        throw fail("bad \\u escape");
                    }
                    pos += 4;
                }
                default -> throw fail("bad escape \\" + e);
            }
        }
    }

    private Double readNumber() {
        int start = pos;
        while (pos < text.length() && "+-0123456789.eE".indexOf(text.charAt(pos)) >= 0) pos++;
        try {
            return Double.valueOf(text.substring(start, pos));
        } catch (NumberFormatException ex) {
            throw fail("bad number");
        }
    }

    private Object readWord(String word, Object value) {
        if (!text.startsWith(word, pos)) throw fail("unexpected word");
        pos += word.length();
        return value;
    }

    private void skipSpaces() {
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
    }

    private char peek() {
        return pos < text.length() ? text.charAt(pos) : '\0';
    }

    private char next() {
        if (pos >= text.length()) throw fail("unexpected end of the text");
        return text.charAt(pos++);
    }

    private void expect(char c) {
        if (next() != c) throw fail("expected '" + c + "'");
    }

    private IllegalArgumentException fail(String what) {
        return new IllegalArgumentException("Invalid JSON at character " + pos + ": " + what + ".");
    }
}
