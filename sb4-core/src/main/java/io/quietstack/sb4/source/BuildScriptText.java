package io.quietstack.sb4.source;

import java.util.ArrayList;
import java.util.List;

/**
 * Comment-free view of Gradle build scripts ({@code //} and {@code /*}{@code *}{@code /}, string literals kept,
 * multi-line strings blanked) and of TOML / properties files ({@code #}). One output line per raw line, so line
 * numbers stay 1:1.
 */
public final class BuildScriptText {
    private static final String TRIPLE = "\"\"\"";

    private BuildScriptText() {
    }

    /** Gradle Groovy / Kotlin DSL: slash comments, no hash comments. */
    public static List<String> gradle(List<String> lines) {
        return strip(lines, true, false);
    }

    /** {@code libs.versions.toml} and {@code gradle-wrapper.properties}: hash comments, no slash comments. */
    public static List<String> toml(List<String> lines) {
        return strip(lines, false, true);
    }

    static List<String> strip(List<String> lines, boolean slashComments, boolean hashComments) {
        List<String> out = new ArrayList<>(lines.size());
        boolean block = false;
        String quote = null;
        for (String raw : lines) {
            StringBuilder sb = new StringBuilder(raw.length());
            int length = raw.length();
            int start = 0;
            if (TRIPLE.equals(quote)) {
                // inside a multi-line string: everything up to the closing quotes is string content, not code
                int close = raw.indexOf(TRIPLE);
                if (close < 0) {
                    out.add("");
                    continue;
                }
                quote = null;
                start = close + TRIPLE.length();
            }
            for (int i = start; i < length; i++) {
                char c = raw.charAt(i);
                char next = i + 1 < length ? raw.charAt(i + 1) : '\0';
                if (block) {
                    if (c == '*' && next == '/') {
                        block = false;
                        i++;
                    }
                    continue;
                }
                if (quote != null) {
                    if (c == '\\' && next != '\0') {
                        sb.append(c).append(next);
                        i++;
                        continue;
                    }
                    sb.append(c);
                    if (String.valueOf(c).equals(quote)) {
                        quote = null;
                    }
                    continue;
                }
                if (slashComments && c == '/' && next == '/') {
                    break;
                }
                if (slashComments && c == '/' && next == '*') {
                    block = true;
                    i++;
                    continue;
                }
                if (c == '"') {
                    if (raw.startsWith(TRIPLE, i)) {
                        sb.append(TRIPLE);
                        int close = raw.indexOf(TRIPLE, i + TRIPLE.length());
                        if (close >= 0) {
                            i = close + TRIPLE.length() - 1;
                        } else {
                            quote = TRIPLE;
                            i += TRIPLE.length() - 1;
                        }
                        continue;
                    }
                    quote = "\"";
                    sb.append(c);
                    continue;
                }
                if (c == '\'') {
                    quote = "'";
                    sb.append(c);
                    continue;
                }
                if (hashComments && c == '#') {
                    break;
                }
                sb.append(c);
            }
            out.add(sb.toString());
        }
        return out;
    }

    /** Unquoted value of a single- or double-quoted literal, or the trimmed raw text. */
    public static String unquote(String value) {
        String trimmed = value.trim();
        if (trimmed.length() >= 2 && (trimmed.charAt(0) == '"' || trimmed.charAt(0) == '\'')
                && trimmed.charAt(trimmed.length() - 1) == trimmed.charAt(0)) {
            return trimmed.substring(1, trimmed.length() - 1);
        }
        return trimmed;
    }
}
