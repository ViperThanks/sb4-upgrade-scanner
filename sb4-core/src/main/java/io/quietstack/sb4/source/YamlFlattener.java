package io.quietstack.sb4.source;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Flattens a Spring Boot YAML document into dotted property keys with line numbers. It supports the subset
 * of YAML that Spring Boot configuration files use in practice: nested maps by indentation, scalars,
 * quoted keys and values, list items ({@code - key: value}) and multi-document files ({@code ---}).
 */
public final class YamlFlattener {
    /** A flattened key/value pair. */
    public record Entry(String key, String value, int line) {
    }

    private static final Pattern KEY_VALUE = Pattern.compile("^([^:#\\s][^:#]*?)\\s*:(?:\\s+(.*))?$");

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
            Matcher matcher = KEY_VALUE.matcher(body);
            if (!matcher.matches()) {
                continue;
            }
            String key = unquote(matcher.group(1).trim());
            String value = matcher.group(2);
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
