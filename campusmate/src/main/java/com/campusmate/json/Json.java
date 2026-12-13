package com.campusmate.json;

import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small, dependency-free JSON parser and writer.
 *
 * OOP concepts: utility class (private constructor + static methods),
 * recursion (parseValue calls itself for nested objects/arrays),
 * method overloading (stringify with and without pretty printing).
 *
 * Parsed values are plain Java types:
 *   object -> LinkedHashMap<String,Object>, array -> ArrayList<Object>,
 *   string -> String, number -> Long or Double, true/false -> Boolean, null -> null.
 */
public final class Json {

    private Json() { }

    // ------------------------------------------------------------------ parse

    public static Object parse(String text) {
        if (text == null) throw new JsonParseException("JSON text is null", 0);
        Parser p = new Parser(text);
        p.skipWhitespace();
        Object value = p.parseValue();
        p.skipWhitespace();
        if (!p.atEnd()) throw new JsonParseException("Unexpected trailing characters", p.pos);
        return value;
    }

    public static JsonObject parseObject(String text) {
        Object value = parse(text);
        if (!(value instanceof Map)) throw new JsonParseException("Expected a JSON object", 0);
        return JsonObject.wrap(value);
    }

    @SuppressWarnings("unchecked")
    public static List<Object> parseArray(String text) {
        Object value = parse(text);
        if (!(value instanceof List)) throw new JsonParseException("Expected a JSON array", 0);
        return (List<Object>) value;
    }

    /** Inner class that keeps the parser state private (encapsulation). */
    private static final class Parser {
        private final String s;
        private int pos;

        Parser(String s) { this.s = s; }

        boolean atEnd() { return pos >= s.length(); }

        void skipWhitespace() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++;
        }

        char peek() {
            if (atEnd()) throw new JsonParseException("Unexpected end of JSON", pos);
            return s.charAt(pos);
        }

        Object parseValue() {
            skipWhitespace();
            char c = peek();
            switch (c) {
                case '{': return parseObject();
                case '[': return parseArray();
                case '"': return parseString();
                case 't': expectWord("true"); return Boolean.TRUE;
                case 'f': expectWord("false"); return Boolean.FALSE;
                case 'n': expectWord("null"); return null;
                default:
                    if (c == '-' || Character.isDigit(c)) return parseNumber();
                    throw new JsonParseException("Unexpected character '" + c + "'", pos);
            }
        }

        void expectWord(String word) {
            if (!s.startsWith(word, pos)) throw new JsonParseException("Expected '" + word + "'", pos);
            pos += word.length();
        }

        Map<String, Object> parseObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++; // {
            skipWhitespace();
            if (peek() == '}') { pos++; return map; }
            while (true) {
                skipWhitespace();
                if (peek() != '"') throw new JsonParseException("Expected property name", pos);
                String key = parseString();
                skipWhitespace();
                if (peek() != ':') throw new JsonParseException("Expected ':'", pos);
                pos++;
                map.put(key, parseValue());
                skipWhitespace();
                char c = peek();
                pos++;
                if (c == '}') return map;
                if (c != ',') throw new JsonParseException("Expected ',' or '}'", pos - 1);
            }
        }

        List<Object> parseArray() {
            List<Object> list = new ArrayList<>();
            pos++; // [
            skipWhitespace();
            if (peek() == ']') { pos++; return list; }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                char c = peek();
                pos++;
                if (c == ']') return list;
                if (c != ',') throw new JsonParseException("Expected ',' or ']'", pos - 1);
            }
        }

        String parseString() {
            pos++; // opening quote
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (atEnd()) throw new JsonParseException("Unterminated string", pos);
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (atEnd()) throw new JsonParseException("Bad escape", pos);
                    char e = s.charAt(pos++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 > s.length()) throw new JsonParseException("Bad unicode escape", pos);
                            try {
                                sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                            } catch (NumberFormatException ex) {
                                throw new JsonParseException("Bad unicode escape", pos);
                            }
                            pos += 4;
                            break;
                        default: throw new JsonParseException("Bad escape '\\" + e + "'", pos);
                    }
                } else {
                    sb.append(c);
                }
            }
        }

        Object parseNumber() {
            int start = pos;
            if (peek() == '-') pos++;
            boolean decimal = false;
            while (!atEnd()) {
                char c = s.charAt(pos);
                if (Character.isDigit(c)) { pos++; }
                else if (c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') { decimal = true; pos++; }
                else break;
            }
            String num = s.substring(start, pos);
            try {
                if (!decimal) return Long.parseLong(num);
                return Double.parseDouble(num);
            } catch (NumberFormatException ex) {
                throw new JsonParseException("Invalid number '" + num + "'", start);
            }
        }
    }

    // ------------------------------------------------------------------ write

    public static String stringify(Object value) {
        StringBuilder sb = new StringBuilder();
        write(sb, normalize(value), false, 0);
        return sb.toString();
    }

    public static String stringify(Object value, boolean pretty) {
        StringBuilder sb = new StringBuilder();
        write(sb, normalize(value), pretty, 0);
        return sb.toString();
    }

    /**
     * Converts any supported Java object into plain JSON types.
     * Demonstrates runtime polymorphism via instanceof checks on interfaces.
     */
    public static Object normalize(Object v) {
        if (v == null || v instanceof String || v instanceof Boolean) return v;
        if (v instanceof Number) return v;
        if (v instanceof JsonObject) return normalize(((JsonObject) v).toMap());
        if (v instanceof JsonSerializable) return normalize(((JsonSerializable) v).toJson());
        if (v instanceof Enum<?>) return ((Enum<?>) v).name();
        if (v instanceof Temporal) return v.toString();
        if (v instanceof Character) return v.toString();
        if (v instanceof Map<?, ?>) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) out.put(String.valueOf(e.getKey()), normalize(e.getValue()));
            return out;
        }
        if (v instanceof Collection<?>) {
            List<Object> out = new ArrayList<>();
            for (Object o : (Collection<?>) v) out.add(normalize(o));
            return out;
        }
        if (v instanceof Object[]) {
            List<Object> out = new ArrayList<>();
            for (Object o : (Object[]) v) out.add(normalize(o));
            return out;
        }
        return v.toString();
    }

    private static void write(StringBuilder sb, Object v, boolean pretty, int indent) {
        if (v == null) { sb.append("null"); return; }
        if (v instanceof String) { writeString(sb, (String) v); return; }
        if (v instanceof Boolean) { sb.append(v); return; }
        if (v instanceof Double || v instanceof Float) {
            double d = ((Number) v).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) { sb.append("null"); return; }
            if (d == Math.rint(d) && Math.abs(d) < 1e15) sb.append((long) d).append(".0");
            else sb.append(d);
            return;
        }
        if (v instanceof Number) { sb.append(v); return; }
        if (v instanceof Map<?, ?>) {
            Map<?, ?> m = (Map<?, ?>) v;
            if (m.isEmpty()) { sb.append("{}"); return; }
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                newline(sb, pretty, indent + 1);
                writeString(sb, String.valueOf(e.getKey()));
                sb.append(pretty ? ": " : ":");
                write(sb, e.getValue(), pretty, indent + 1);
            }
            newline(sb, pretty, indent);
            sb.append('}');
            return;
        }
        if (v instanceof List<?>) {
            List<?> l = (List<?>) v;
            if (l.isEmpty()) { sb.append("[]"); return; }
            sb.append('[');
            for (int i = 0; i < l.size(); i++) {
                if (i > 0) sb.append(',');
                newline(sb, pretty, indent + 1);
                write(sb, l.get(i), pretty, indent + 1);
            }
            newline(sb, pretty, indent);
            sb.append(']');
            return;
        }
        writeString(sb, v.toString());
    }

    private static void newline(StringBuilder sb, boolean pretty, int indent) {
        if (!pretty) return;
        sb.append('\n');
        for (int i = 0; i < indent; i++) sb.append("  ");
    }

    private static void writeString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20 || c == ' ' || c == ' ' || c == '<' || c == '>') {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }
}
