package io.quietstack.sb4.source;

import java.util.ArrayList;
import java.util.List;

/**
 * Flattens a Spring Boot YAML document into dotted property keys with line numbers. It supports the subset
 * of YAML that Spring Boot configuration files use in practice: nested maps by indentation, scalars,
 * quoted keys and values, list items ({@code - key: value}) and multi-document files ({@code ---}).
 */
public final class YamlFlattener {
    /** A flattened key/value pair. */
    public record Entry(String key, String value, int line) {
    }

    private YamlFlattener() {
    }

    public static List<Entry> flatten(List<String> lines) {
        List<Entry> entries = new ArrayList<>();
        List<Object[]> stack = new ArrayList<>(); // [indent, segment]
        for (int i = 0; i < lines.size(); i++) {
            String raw = lines.get(i);
            String content = stripComment(raw);
            String trimmed = content.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.equals("---") || trimmed.startsWith("--- ")) {
                stack.clear();
                continue;
            }
            if (trimmed.startsWith("%")) {
                continue;
            }
            int indent = indentOf(content);
            String body = trimmed;
            int effectiveIndent = indent;
            if (body.startsWith("- ")) {
                body = body.substring(2).trim();
                effectiveIndent = indent + 2;
            } else if (body.equals("-")) {
                continue;
            }
            // 线性扫描切分 "key: value"：旧正则 "^([^:#\\s][^:#]*?)\\s*:..." 在无冒号的长行上会二次回溯（O(n·w)）导致扫描挂死
            String[] pair = splitKeyValue(body);
            if (pair == null) {
                continue;
            }
            String key = unquote(pair[0].trim());
            String value = pair[1];
            while (!stack.isEmpty() && (Integer) stack.get(stack.size() - 1)[0] >= effectiveIndent) {
                stack.remove(stack.size() - 1);
            }
            StringBuilder path = new StringBuilder();
            for (Object[] frame : stack) {
                path.append(frame[1]).append('.');
            }
            path.append(key);
            if (value == null || value.isEmpty()) {
                stack.add(new Object[] {effectiveIndent, key});
            } else {
                entries.add(new Entry(path.toString(), unquote(value.trim()), i + 1));
            }
        }
        return entries;
    }

    /**
     * Splits one YAML line into {@code [key, value]} (value is null when empty), or returns null when the line is not
     * a key/value pair. Equivalent to the old regex {@code ^([^:#\s][^:#]*?)\s*:(?:\s+(.*))?$}: the first character
     * may not be whitespace, {@code :} or {@code #}, no {@code #} may precede the colon, and a non-empty value must
     * start with whitespace.
     */
    private static String[] splitKeyValue(String body) {
        if (body.isEmpty()) {
            return null;
        }
        char first = body.charAt(0);
        if (first == ':' || first == '#' || Character.isWhitespace(first)) {
            return null;
        }
        int colon = -1;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '#') {
                return null;
            }
            if (c == ':') {
                colon = i;
                break;
            }
        }
        if (colon < 0) {
            return null;
        }
        String key = body.substring(0, colon);
        String rest = body.substring(colon + 1);
        if (rest.isEmpty()) {
            return new String[] {key, null};
        }
        if (!Character.isWhitespace(rest.charAt(0))) {
            return null;
        }
        int valueStart = 1;
        while (valueStart < rest.length() && Character.isWhitespace(rest.charAt(valueStart))) {
            valueStart++;
        }
        return new String[] {key, rest.substring(valueStart)};
    }

    /** Cuts a {@code #} comment that starts the line or follows whitespace, honouring quotes (shared with the JDK launch-file rules). */
    public static String stripComment(String line) {
        boolean inSingle = false;
        boolean inDouble = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\'' && !inDouble) {
                inSingle = !inSingle;
            } else if (c == '"' && !inSingle) {
                inDouble = !inDouble;
            } else if (c == '#' && !inSingle && !inDouble && (i == 0 || Character.isWhitespace(line.charAt(i - 1)))) {
                return line.substring(0, i);
            }
        }
        return line;
    }

    private static int indentOf(String content) {
        int indent = 0;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c == ' ') {
                indent++;
            } else if (c == '\t') {
                indent += 2;
            } else {
                break;
            }
        }
        return indent;
    }

    private static String unquote(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }
}
