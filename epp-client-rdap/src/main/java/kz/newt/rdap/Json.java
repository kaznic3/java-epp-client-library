package kz.newt.rdap;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal RFC 8259 JSON reader for RDAP responses: objects become {@code Map<String, Object>} in
 * document order, arrays {@code List<Object>}, numbers {@link BigDecimal}, plus String, Boolean and
 * null. Nesting depth is limited to protect against hostile input.
 */
public final class Json {
    private static final int MAX_DEPTH = 256;

    private final String text;
    private int position;

    private Json(String text) {
        this.text = text;
    }

    /**
     * Parses one JSON value that spans the whole text.
     *
     * @param text JSON document
     * @return Map, List, BigDecimal, String, Boolean, or null for the JSON null literal
     * @throws IllegalArgumentException if the text is not valid JSON or nests too deeply
     */
    public static Object parse(String text) {
        Json parser = new Json(text);
        parser.whitespace();
        Object value = parser.value(0);
        parser.whitespace();
        if (parser.position != text.length()) throw parser.error("Trailing characters");
        return value;
    }

    /**
     * Views a parsed value as an object.
     *
     * @param value parsed JSON value
     * @return the map, or an empty map when value is not an object
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> object(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    /**
     * Views a parsed value as an array.
     *
     * @param value parsed JSON value
     * @return the list, or an empty list when value is not an array
     */
    @SuppressWarnings("unchecked")
    public static List<Object> array(Object value) {
        return value instanceof List<?> list ? (List<Object>) list : List.of();
    }

    /**
     * Converts a parsed value to text.
     *
     * @param value parsed JSON value
     * @return the string itself, its toString() form, or an empty string for null
     */
    public static String string(Object value) {
        return value instanceof String string ? string : value == null ? "" : value.toString();
    }

    private Object value(int depth) {
        if (depth > MAX_DEPTH) throw error("JSON nesting is too deep");
        if (position >= text.length()) throw error("Unexpected end of JSON");
        char current = text.charAt(position);
        return switch (current) {
            case '{' -> object(depth);
            case '[' -> array(depth);
            case '"' -> string();
            case 't' -> literal("true", Boolean.TRUE);
            case 'f' -> literal("false", Boolean.FALSE);
            case 'n' -> literal("null", null);
            default -> {
                if (current == '-' || (current >= '0' && current <= '9')) yield number();
                throw error("Unexpected character '" + current + "'");
            }
        };
    }

    private Map<String, Object> object(int depth) {
        Map<String, Object> result = new LinkedHashMap<>();
        position++;
        whitespace();
        if (peek('}')) {
            position++;
            return result;
        }
        while (true) {
            whitespace();
            if (!peek('"')) throw error("Expected object key");
            String key = string();
            whitespace();
            expect(':');
            whitespace();
            result.put(key, value(depth + 1));
            whitespace();
            if (peek(',')) {
                position++;
            } else {
                expect('}');
                return result;
            }
        }
    }

    private List<Object> array(int depth) {
        List<Object> result = new ArrayList<>();
        position++;
        whitespace();
        if (peek(']')) {
            position++;
            return result;
        }
        while (true) {
            whitespace();
            result.add(value(depth + 1));
            whitespace();
            if (peek(',')) {
                position++;
            } else {
                expect(']');
                return result;
            }
        }
    }

    private String string() {
        position++;
        StringBuilder result = new StringBuilder();
        while (true) {
            if (position >= text.length()) throw error("Unterminated string");
            char current = text.charAt(position++);
            if (current == '"') return result.toString();
            if (current < 0x20) throw error("Control character in string");
            if (current != '\\') {
                result.append(current);
                continue;
            }
            if (position >= text.length()) throw error("Unterminated escape");
            char escape = text.charAt(position++);
            switch (escape) {
                case '"', '\\', '/' -> result.append(escape);
                case 'b' -> result.append('\b');
                case 'f' -> result.append('\f');
                case 'n' -> result.append('\n');
                case 'r' -> result.append('\r');
                case 't' -> result.append('\t');
                case 'u' -> {
                    if (position + 4 > text.length()) throw error("Bad unicode escape");
                    try {
                        result.append(
                                (char)
                                        Integer.parseInt(
                                                text.substring(position, position + 4), 16));
                    } catch (NumberFormatException exception) {
                        throw error("Bad unicode escape");
                    }
                    position += 4;
                }
                default -> throw error("Bad escape \\" + escape);
            }
        }
    }

    private BigDecimal number() {
        int start = position;
        if (peek('-')) position++;
        while (position < text.length() && "0123456789.eE+-".indexOf(text.charAt(position)) >= 0)
            position++;
        try {
            return new BigDecimal(text.substring(start, position));
        } catch (NumberFormatException exception) {
            throw error("Bad number");
        }
    }

    private Object literal(String word, Object value) {
        if (!text.startsWith(word, position)) throw error("Unexpected literal");
        position += word.length();
        return value;
    }

    private void whitespace() {
        while (position < text.length() && " \t\r\n".indexOf(text.charAt(position)) >= 0)
            position++;
    }

    private boolean peek(char expected) {
        return position < text.length() && text.charAt(position) == expected;
    }

    private void expect(char expected) {
        if (!peek(expected)) throw error("Expected '" + expected + "'");
        position++;
    }

    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException(message + " at offset " + position);
    }
}
