package io.quietstack.sb4.source;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JavaTextTest {

    @Test
    void stripsLineAndBlockCommentsAndLiterals() {
        List<String> stripped = JavaText.strip(List.of(
                "int a = 1; // trailing @MockBean",
                "/* block com.fasterxml.jackson.databind.ObjectMapper */ int b = 2;",
                "String s = \"antMatchers(\"; char c = 'x';",
                "int d = 3; /* multi",
                "line */ int e = 4; // end",
                "String t = \"escaped \\\" quote\"; int f = 5;",
                "String tb = \"\"\"",
                "  text block with \"quotes\" and // comments",
                "  \"\"\"; int g = 6;"
        ));
        assertEquals(9, stripped.size());
        assertEquals("int a = 1;", stripped.get(0).trim());
        assertEquals("int b = 2;", stripped.get(1).trim());
        assertEquals("int d = 3;", stripped.get(3).trim());
        assertEquals("int e = 4;", stripped.get(4).trim());
        assertEquals("String tb =", stripped.get(6).trim());
        assertEquals("", stripped.get(7).trim());
        assertEquals("; int g = 6;", stripped.get(8).trim());
        assertEquals(List.of(32, 66, 40, 19, 25, 41, 15, 42, 17), stripped.stream().map(String::length).toList());
        assertEquals("String s = ; char c = ;", normalize(stripped.get(2)));
        assertEquals("String t = ; int f = 5;", normalize(stripped.get(5)));
    }

    @Test
    void keepsLengthPerLineSoColumnsStayStable() {
        List<String> stripped = JavaText.strip(List.of("x = \"abc\"; // 12345"));
        assertEquals(19, stripped.get(0).length());
        assertEquals("x =      ;", stripped.get(0).trim());
    }

    @Test
    void emptyStringLiteralsDoNotConfuseTheState() {
        assertEquals("String a =   ; String b =   ;", JavaText.stripLine("String a = \"\"; String b = \"\";"));
        assertEquals("call(  , x);", JavaText.stripLine("call(\"\", x);"));
    }

    @Test
    void sourceFileCollectsImportsOnlyFromCode() {
        SourceFile file = SourceFile.of(java.nio.file.Paths.get(""), "src/main/java/demo/Sample.java",
                "package demo;\n// import com.fasterxml.jackson.databind.ObjectMapper;\nimport tools.jackson.databind.json.JsonMapper;\nimport static org.junit.jupiter.api.Assertions.assertTrue;\n");
        assertEquals(FileKind.JAVA, file.kind());
        assertEquals(2, file.imports().size());
        assertTrue(file.imports().contains("tools.jackson.databind.json.JsonMapper"));
        assertTrue(file.imports().contains("org.junit.jupiter.api.Assertions.assertTrue"));
        assertFalse(file.imports().contains("com.fasterxml.jackson.databind.ObjectMapper"));
        assertFalse(file.isTest());
        assertTrue(SourceFile.of(java.nio.file.Paths.get(""), "src/test/java/demo/SampleTest.java", "x").isTest());
        assertTrue(SourceFile.of(java.nio.file.Paths.get(""), "module-a/src/test/java/demo/SampleTest.java", "x").isTest());
    }

    @Test
    void kindDetection() {
        assertEquals(FileKind.JAVA, SourceFile.kindOf("a/b/C.java"));
        assertEquals(FileKind.POM, SourceFile.kindOf("module/pom.xml"));
        assertEquals(FileKind.YAML, SourceFile.kindOf("src/main/resources/application.yaml"));
        assertEquals(FileKind.PROPERTIES, SourceFile.kindOf("src/test/resources/test.properties"));
        assertEquals(FileKind.OTHER, SourceFile.kindOf("README.md"));
        assertEquals(FileKind.OTHER, SourceFile.kindOf("Dockerfile.md"), "documentation named after a Dockerfile is not a launch file");
        assertEquals(FileKind.SPRING_FACTORIES, SourceFile.kindOf("src/main/resources/META-INF/spring.factories"));
        assertEquals(FileKind.OTHER, SourceFile.kindOf("src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports"));
        assertEquals(FileKind.DOCKERFILE, SourceFile.kindOf("Dockerfile"));
        assertEquals(FileKind.DOCKERFILE, SourceFile.kindOf("deploy/Dockerfile.prod"));
        assertEquals(FileKind.DOCKERFILE, SourceFile.kindOf("docker/api.dockerfile"));
        assertEquals(FileKind.SCRIPT, SourceFile.kindOf("start.sh"));
        assertEquals(FileKind.SCRIPT, SourceFile.kindOf("jvm.options"));
        assertEquals(FileKind.SCRIPT, SourceFile.kindOf("Procfile"));
    }

    @Test
    void escapedQuotesInsideATextBlockDoNotCloseIt() {
        List<String> raw = List.of(
                "String doc = \"\"\"",
                "  three quotes: \\\"\"\" and more",
                "  \"\"\";",
                "ObjectMapper mapper = new ObjectMapper();");
        List<String> stripped = JavaText.strip(raw);
        assertEquals(raw.stream().map(String::length).toList(), stripped.stream().map(String::length).toList(), "width per line is preserved");
        assertEquals("", stripped.get(1).trim(), "\\\"\"\" is an escaped quote followed by content, not the closing delimiter");
        assertEquals(";", stripped.get(2).trim());
        assertEquals("ObjectMapper mapper = new ObjectMapper();", stripped.get(3).trim(), "code after the real closing delimiter is code again");
        // an end-of-line backslash (line continuation) stays inside the block as well
        List<String> continued = JavaText.strip(List.of("String t = \"\"\"", "  a\\", "  b\"\"\"; int x = 1;"));
        assertEquals("", continued.get(1).trim());
        assertEquals("; int x = 1;", continued.get(2).trim());
    }

    @Test
    void crlfLineEndingsAreNormalised() {
        SourceFile file = SourceFile.of(java.nio.file.Paths.get(""), "x.java", "a;\r\nb;\rc;\n");
        assertEquals(List.of("a;", "b;", "c;"), file.lines());
    }

    private static String normalize(String line) {
        return line.trim().replaceAll("\\s+", " ");
    }
}
