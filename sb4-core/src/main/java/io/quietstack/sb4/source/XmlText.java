package io.quietstack.sb4.source;

import java.util.ArrayList;
import java.util.List;

/**
 * Line-preserving view of an XML file with comments blanked: every character between {@code <!--} and
 * {@code -->} (across lines) becomes a space, so line-oriented rules on a POM never fire on a commented-out
 * {@code <java.version>1.8</java.version>} or {@code <source>} while real elements keep their line numbers.
 * The StAX model parser ignores comments anyway; this is for the raw-line regex passes.
 */
public final class XmlText {
    private static final String OPEN = "<!--";
    private static final String CLOSE = "-->";

    private XmlText() {
    }

    public static List<String> withoutComments(List<String> lines) {
        List<String> out = new ArrayList<>(lines.size());
        boolean inComment = false;
        for (String line : lines) {
            if (!inComment && !line.contains(OPEN)) {
                out.add(line);
                continue;
            }
            StringBuilder sb = new StringBuilder(line.length());
            int i = 0;
            while (i < line.length()) {
                if (inComment) {
                    int end = line.indexOf(CLOSE, i);
                    if (end < 0) {
                        sb.append(" ".repeat(line.length() - i));
                        i = line.length();
                    } else {
                        sb.append(" ".repeat(end + CLOSE.length() - i));
                        i = end + CLOSE.length();
                        inComment = false;
                    }
                } else {
                    int start = line.indexOf(OPEN, i);
                    if (start < 0) {
                        sb.append(line, i, line.length());
                        i = line.length();
                    } else {
                        sb.append(line, i, start);
                        i = start;
                        inComment = true;
                    }
                }
            }
            out.add(sb.toString());
        }
        return out;
    }
}
