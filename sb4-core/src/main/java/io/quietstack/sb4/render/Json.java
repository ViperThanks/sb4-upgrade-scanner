package io.quietstack.sb4.render;

import java.util.Iterator;
import java.util.Map;

/** Minimal deterministic JSON writer (insertion-ordered maps, 2-space indent, strict escaping). */
public final class Json {
    private Json() {
    }

    public static String write(Object value) {
        StringBuilder sb = new StringBuilder();
        writeValue(sb, value, 0);
        sb.append('\n');
        return sb.toString();
    }

    private static void writeValue(StringBuilder sb, Object value, int indent) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof String s) {
            string(sb, s);
        } else if (value instanceof Boolean || value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            sb.append(value);
        } else if (value instanceof Double d) {
            if (d.isNaN() || d.isInfinite()) {
                sb.append("null");
            } else {
                sb.append(d.longValue() == d ? String.valueOf(d.longValue()) : String.valueOf(d));
            }
        } else if (value instanceof Float f) {
            writeValue(sb, f.doubleValue(), indent);
        } else if (value instanceof Number n) {
            sb.append(n);
        } else if (value instanceof Enum<?> e) {
            string(sb, e.name());
        } else if (value instanceof Map<?, ?> map) {
            writeObject(sb, map, indent);
        } else if (value instanceof Iterable<?> iterable) {
            writeArray(sb, iterable.iterator(), indent);
        } else if (value instanceof Object[] array) {
            writeArray(sb, java.util.Arrays.asList(array).iterator(), indent);
        } else {
            string(sb, value.toString());
        }
    }

    private static void writeObject(StringBuilder sb, Map<?, ?> map, int indent) {
        if (map.isEmpty()) {
            sb.append("{}");
            return;
        }
        sb.append("{\n");
        int i = 0;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            indent(sb, indent + 1);
            string(sb, String.valueOf(entry.getKey()));
            sb.append(": ");
            writeValue(sb, entry.getValue(), indent + 1);
            if (++i < map.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        indent(sb, indent);
        sb.append('}');
    }

    private static void writeArray(StringBuilder sb, Iterator<?> iterator, int indent) {
        if (!iterator.hasNext()) {
            sb.append("[]");
            return;
        }
        sb.append("[\n");
        int i = 0;
        while (iterator.hasNext()) {
            indent(sb, indent + 1);
            writeValue(sb, iterator.next(), indent + 1);
            if (iterator.hasNext()) {
                sb.append(',');
            }
            sb.append('\n');
            i++;
        }
        indent(sb, indent);
        sb.append(']');
    }

    private static void indent(StringBuilder sb, int levels) {
        sb.append("  ".repeat(levels));
    }

    static void string(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '<' -> sb.append("\\u003c");
                case '>' -> sb.append("\\u003e");
                case '&' -> sb.append("\\u0026");
                case '\u2028' -> sb.append("\\u2028");
                case '\u2029' -> sb.append("\\u2029");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }
}
