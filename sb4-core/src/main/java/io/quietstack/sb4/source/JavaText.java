package io.quietstack.sb4.source;

import java.util.ArrayList;
import java.util.List;

/**
 * Line-preserving stripper for Java source: replaces comments, string literals, char literals and text
 * blocks with spaces so regex rules cannot fire on prose such as {@code // TODO drop @MockBean} or on
 * literals such as {@code "antMatchers("}. Output has exactly one same-length string per input line.
 */
public final class JavaText {
    private static final int CODE = 0;
    private static final int LINE_COMMENT = 1;
    private static final int BLOCK_COMMENT = 2;
    private static final int STRING = 3;
    private static final int CHAR = 4;
    private static final int TEXT_BLOCK = 5;

    private JavaText() {
    }

    public static List<String> strip(List<String> lines) {
        List<String> out = new ArrayList<>(lines.size());
        int state = CODE;
        for (String line : lines) {
            StringBuilder sb = new StringBuilder(line.length());
            int i = 0;
            while (i < line.length()) {
                char c = line.charAt(i);
                switch (state) {
                    case CODE -> {
                        if (c == '/' && i + 1 < line.length()) {
                            char next = line.charAt(i + 1);
                            if (next == '/') {
                                state = LINE_COMMENT;
                                sb.append("  ");
                                i += 2;
                                continue;
                            }
                            if (next == '*') {
                                state = BLOCK_COMMENT;
                                sb.append("  ");
                                i += 2;
                                continue;
                            }
                        }
                        if (c == '"') {
                            if (i + 2 < line.length() && line.charAt(i + 1) == '"' && line.charAt(i + 2) == '"') {
                                state = TEXT_BLOCK;
                                sb.append("   ");
                                i += 3;
                            } else {
                                state = STRING;
                                sb.append(' ');
                                i++;
                            }
                            continue;
                        }
                        if (c == '\'') {
                            state = CHAR;
                            sb.append(' ');
                            i++;
                            continue;
                        }
                        sb.append(c);
                        i++;
                    }
                    case LINE_COMMENT -> {
                        sb.append(' ');
                        i++;
                    }
                    case BLOCK_COMMENT -> {
                        if (c == '*' && i + 1 < line.length() && line.charAt(i + 1) == '/') {
                            sb.append("  ");
                            i += 2;
                            state = CODE;
                        } else {
                            sb.append(' ');
                            i++;
                        }
                    }
                    case STRING, CHAR -> {
                        char quote = state == STRING ? '"' : '\'';
                        if (c == '\\' && i + 1 < line.length()) {
                            sb.append("  ");
                            i += 2;
                        } else if (c == quote) {
                            sb.append(' ');
                            i++;
                            state = CODE;
                        } else {
                            sb.append(' ');
                            i++;
                        }
                    }
                    case TEXT_BLOCK -> {
                        if (c == '\\' && i + 1 < line.length()) {
                            // an escaped quote is content: \""" must not close the block (JLS 3.10.6)
                            sb.append("  ");
                            i += 2;
                        } else if (c == '"' && i + 2 < line.length() && line.charAt(i + 1) == '"' && line.charAt(i + 2) == '"') {
                            sb.append("   ");
                            i += 3;
                            state = CODE;
                        } else {
                            sb.append(c == '\t' ? '\t' : ' ');
                            i++;
                        }
                        // a text block always closes with """ so no end-of-line special case is needed
                    }
                    default -> {
                        sb.append(' ');
                        i++;
                    }
                }
            }
            if (state == LINE_COMMENT) {
                state = CODE;
            }
            out.add(sb.toString());
        }
        return out;
    }

    /** Convenience for tests and single-line checks. */
    public static String stripLine(String line) {
        return strip(List.of(line)).get(0);
    }
}
