package io.quietstack.sb4.source;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class XmlTextTest {

    static String blank(String text) {
        return " ".repeat(text.length());
    }

    @Test
    void blanksSingleAndMultiLineCommentsButKeepsLineNumbersAndWidths() {
        List<String> raw = List.of(
                "<properties>",
                "  <!-- <java.version>1.8</java.version> <source>1.8</source> -->",
                "  <java.version>17</java.version> <!-- pinned after the upgrade -->",
                "  <!--",
                "    <maven.compiler.source>1.8</maven.compiler.source>",
                "    <maven.compiler.target>1.8</maven.compiler.target>  --> <target>17</target>",
                "  <release>17</release>",
                "</properties>");
        List<String> masked = XmlText.withoutComments(raw);
        assertEquals(raw.size(), masked.size(), "one output line per input line");
        assertEquals(raw.stream().map(String::length).toList(), masked.stream().map(String::length).toList(), "same width per line");
        assertEquals("<properties>", masked.get(0));
        assertEquals(blank(raw.get(1)), masked.get(1), "a one-line comment is blanked entirely");
        assertEquals("  <java.version>17</java.version>" + blank(" <!-- pinned after the upgrade -->"), masked.get(2), "element kept, trailing comment blanked");
        assertEquals(blank(raw.get(3)), masked.get(3), "comment opener line");
        assertEquals(blank(raw.get(4)), masked.get(4), "inside the comment");
        assertEquals(blank("    <maven.compiler.target>1.8</maven.compiler.target>  -->") + " <target>17</target>", masked.get(5),
                "everything up to --> is blanked, the rest of the line survives");
        assertEquals("  <release>17</release>", masked.get(6));
        assertEquals("</properties>", masked.get(7));
    }

    @Test
    void leavesLinesWithoutCommentsUntouched() {
        List<String> raw = List.of("<project>", "  <url>http://x/?a=1&lt;!--b--&amp;--&gt;</url>", "  <name>a--b</name>", "</project>");
        List<String> masked = XmlText.withoutComments(raw);
        assertEquals(raw, masked, "entity-escaped pseudo comments and bare -- are not comments");
        assertSame(raw.get(0), masked.get(0), "comment-free lines are passed through as-is");
    }

    @Test
    void unterminatedCommentBlanksTheRestOfFile() {
        List<String> raw = List.of("<project>", "<!-- never closed", "<java.version>1.8</java.version>");
        assertEquals(List.of("<project>", blank(raw.get(1)), blank(raw.get(2))), XmlText.withoutComments(raw));
    }

    @Test
    void twoCommentsOnOneLineAndCloseBeforeOpen() {
        assertEquals(List.of(blank("<!-- a -->") + "<x/>" + blank("<!-- b -->")), XmlText.withoutComments(List.of("<!-- a --><x/><!-- b -->")));
        List<String> reopened = XmlText.withoutComments(List.of("<!--", "--><java.version>1.8</java.version><!--", "still comment"));
        assertEquals(blank("<!--"), reopened.get(0));
        assertEquals(blank("-->") + "<java.version>1.8</java.version>" + blank("<!--"), reopened.get(1),
                "the --> on line 2 closes the comment opened on line 1; the reopened comment blanks line 3");
        assertEquals(blank("still comment"), reopened.get(2));
    }
}
