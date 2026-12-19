package io.quietstack.sb4.source;

import java.util.ArrayList;
import java.util.List;

/** Flattens {@code .properties} lines, honouring {@code #}/{@code !} comments and backslash continuations. */
public final class PropertiesParser {
    public record Entry(String key, String value, int line) {
    }

    private PropertiesParser() {
    }

    public static List<Entry> parse(List<String> lines) {
        List<Entry> entries = new ArrayList<>();
        int index = 0;
        while (index < lines.size()) {
            String raw = lines.get(index);
            int startLine = index + 1;
            String logical = raw;
            while (logical.endsWith("\\") && index + 1 < lines.size()) {
                index++;
                logical = logical.substring(0, logical.length() - 1) + lines.get(index);
            }
            index++;
            String line = logical.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) {
                continue;
            }
            int separator = -1;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '\\') {
                    i++;
                    continue;
                }
                if (c == '=' || c == ':') {
                    separator = i;
                    break;
                }
                if (Character.isWhitespace(c)) {
                    separator = i;
                    break;
                }
            }
            if (separator < 0) {
                entries.add(new Entry(line, "", startLine));
                continue;
            }
            String key = line.substring(0, separator).trim();
            String rest = line.substring(separator).trim();
            if (!rest.isEmpty() && (rest.charAt(0) == '=' || rest.charAt(0) == ':')) {
                rest = rest.substring(1).trim();
            }
            entries.add(new Entry(key, rest, startLine));
        }
        return entries;
    }
}
