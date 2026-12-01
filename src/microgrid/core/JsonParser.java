package microgrid.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small JSON READER written from scratch (no extra libraries).
 *
 * It turns JSON text into normal Java objects:
 *   object -> Map<String, Object>     array  -> List<Object>
 *   string -> String                  number -> Double
 *   true / false -> Boolean           null   -> null
 *
 * It is a "recursive descent" parser: readValue() looks at the next character
 * and calls readObject(), readArray(), readString() ... which call readValue()
 * again for the values inside them.
 * Bad input throws IllegalArgumentException that says where the problem is.
 */
public final class JsonParser {

    private final String text;
    private int pos;   // index of the next character to read

    private JsonParser(String text) {
        this.text = text;
    }

    /** Parses a whole JSON document. */
    public static Object parse(String text) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("The JSON text is empty");
        JsonParser parser = new JsonParser(text);
        Object value = parser.readValue();
        parser.skipSpaces();
        if (parser.pos != text.length()) throw parser.error("unexpected text after the end");
        return value;
    }

    /** Parses text that must be a JSON object, for example a request body. */
    public static Map<String, Object> parseObject(String text) {
        return asObject(parse(text), "The JSON");
    }

    /** Checks that a parsed value is a JSON object and gives it the right Java type. */
    public static Map<String, Object> asObject(Object value, String what) {
        if (!(value instanceof Map<?, ?>)) {
            throw new IllegalArgumentException(what + " must be a JSON object { ... }");
        }
        @SuppressWarnings("unchecked") // safe: readObject() only ever builds Map<String, Object>
        Map<String, Object> map = (Map<String, Object>) value;
        return map;
    }

    /** Checks that a parsed value is a JSON array. */
    public static List<Object> asArray(Object value, String what) {
        if (!(value instanceof List<?>)) {
            throw new IllegalArgumentException(what + " must be a JSON array [ ... ]");
        }
        @SuppressWarnings("unchecked") // safe: readArray() only ever builds List<Object>
        List<Object> list = (List<Object>) value;
        return list;
    }

    private Object readValue() {
        skipSpaces();
        char c = peek();
        return switch (c) {
            case '{' -> readObject();
            case '[' -> readArray();
            case '"' -> readString();
            case 't' -> readWord("true", Boolean.TRUE);
            case 'f' -> readWord("false", Boolean.FALSE);
            case 'n' -> readWord("null", null);
            default -> {
                if (c == '-' || Character.isDigit(c)) yield readNumber();
                throw error("unexpected character '" + c + "'");
            }
        };
    }

    private Map<String, Object> readObject() {
        Map<String, Object> map = new LinkedHashMap<>(); // keeps the original key order
        pos++; // skip '{'
        skipSpaces();
        if (peek() == '}') { pos++; return map; }
        while (true) {
            skipSpaces();
            if (peek() != '"') throw error("expected a key in double quotes");
            String key = readString();
            skipSpaces();
            expect(':');
            map.put(key, readValue());
            skipSpaces();
            char next = next();
            if (next == '}') return map;
            if (next != ',') throw error("expected ',' or '}'");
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
            char next = next();
            if (next == ']') return list;
            if (next != ',') throw error("expected ',' or ']'");
        }
    }

    private String readString() {
        StringBuilder out = new StringBuilder();
        pos++; // skip the opening quote
        while (true) {
            char c = next();
            if (c == '"') return out.toString();
            if (c != '\\') { out.append(c); continue; }
            char escaped = next();
            switch (escaped) {
                case '"', '\\', '/' -> out.append(escaped);
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 't' -> out.append('\t');
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'u' -> out.append(readUnicodeEscape());
                default -> throw error("unknown escape \\" + escaped);
            }
        }
    }

    private char readUnicodeEscape() {
        if (pos + 4 > text.length()) throw error("bad \\u escape");
        try {
            char c = (char) Integer.parseInt(text.substring(pos, pos + 4), 16);
            pos += 4;
            return c;
        } catch (NumberFormatException e) {
            throw error("bad \\u escape");
        }
    }

    private Double readNumber() {
        int start = pos;
        while (pos < text.length() && "+-0123456789.eE".indexOf(text.charAt(pos)) >= 0) pos++;
        try {
            return Double.valueOf(text.substring(start, pos));
        } catch (NumberFormatException e) {
            throw error("bad number");
        }
    }

    private Object readWord(String word, Object value) {
        if (!text.startsWith(word, pos)) throw error("unexpected word");
        pos += word.length();
        return value;
    }

    private void skipSpaces() {
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
    }

    private char peek() {
        if (pos >= text.length()) throw error("unexpected end of the text");
        return text.charAt(pos);
    }

    private char next() {
        char c = peek();
        pos++;
        return c;
    }

    private void expect(char wanted) {
        if (next() != wanted) throw error("expected '" + wanted + "'");
    }

    private IllegalArgumentException error(String problem) {
        return new IllegalArgumentException("Invalid JSON at position " + pos + ": " + problem);
    }
}
