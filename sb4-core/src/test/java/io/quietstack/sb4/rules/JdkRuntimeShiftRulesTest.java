package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.DOCKERFILE;
import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.file;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static io.quietstack.sb4.rules.RuleTestKit.scan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** JDK-006, JDK-007, JDK-008, JDK-014, JDK-015 and JDK-018: behaviour that changes without a compile error. */
class JdkRuntimeShiftRulesTest {

    // ---------- JDK-006 ----------
    @Test
    void setAccessibleWithoutAddOpensAndClassForNameOnSun_areP1() {
        List<Finding> findings = RuleTestKit.java("JDK-006", """
                package demo;
                import java.lang.reflect.Field;
                public class Sample {
                    void reflect() throws Exception {
                        Field value = String.class.getDeclaredField("value");
                        value.setAccessible(true);
                        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
                        Class<?> mine = Class.forName("demo.Sample");
                    }
                }
                """);
        assertOnly(findings, "JDK-006", 2);
        assertEquals(List.of(6, 7), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("none of the Dockerfiles"), findings.get(0).message());
        assertTrue(findings.get(1).message().contains("Class.forName(\"sun."), findings.get(1).message());
    }

    @Test
    void addOpensInLaunchFileSuppressesSetAccessibleButNotClassForNameOnSun() {
        List<Finding> findings = scan("JDK-006", file(RuleTestKit.MAIN_JAVA, """
                package demo;
                public class Sample {
                    void reflect() throws Exception {
                        Object.class.getDeclaredField("x").setAccessible(true);
                        Class<?> unsafe = Class.forName("com.sun.xml.internal.bind.v2.ContextFactory");
                    }
                }
                """), file(DOCKERFILE, "FROM eclipse-temurin:21-jre\nENV JAVA_OPTS=\"--add-opens=java.base/java.lang=ALL-UNNAMED\"\n"));
        assertOnly(findings, "JDK-006", 1);
        assertEquals(List.of(5), lines(findings));
    }

    @Test
    void varHandlesAndOwnClassReflection_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-006", """
                package demo;
                import java.lang.invoke.MethodHandles;
                import java.lang.invoke.VarHandle;
                public class Sample {
                    static final VarHandle VALUE = MethodHandles.privateLookupIn(Sample.class, MethodHandles.lookup()).findVarHandle(Sample.class, "value", long.class);
                    Class<?> own() throws ClassNotFoundException { return Class.forName("demo.Sample"); }
                }
                """));
    }

    // ---------- JDK-007 ----------
    @Test
    void defaultLocaleAndZhLocaleDateFormats_areP1() {
        List<Finding> findings = RuleTestKit.java("JDK-007", """
                package demo;
                import java.text.DateFormat;
                import java.text.SimpleDateFormat;
                import java.util.Locale;
                public class Sample {
                    SimpleDateFormat a = new SimpleDateFormat("yyyy-MM-dd");
                    SimpleDateFormat b = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
                    SimpleDateFormat c = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
                    SimpleDateFormat d = new SimpleDateFormat(pattern, locale);
                    String e = DateFormat.getDateTimeInstance().format(null);
                    String f = DateFormat.getDateInstance(DateFormat.SHORT);
                    String g = DateFormat.getDateInstance(DateFormat.SHORT, Locale.US);
                    String h = DateFormat.getTimeInstance(DateFormat.SHORT, Locale.CHINESE);
                    String pattern;
                    Locale locale;
                }
                """);
        assertOnly(findings, "JDK-007", 5);
        assertEquals(List.of(6, 7, 10, 11, 13), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(1).message().contains("Locale.CHINA"), findings.get(1).message());
        assertTrue(findings.get(3).message().contains("a style but no locale"), findings.get(3).message());
    }

    @Test
    void rootLocaleAndDateTimeFormatter_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-007", """
                package demo;
                import java.text.DateFormat;
                import java.text.SimpleDateFormat;
                import java.time.format.DateTimeFormatter;
                import java.util.Locale;
                public class Sample {
                    DateTimeFormatter machine = DateTimeFormatter.ofPattern("yyyy-MM-dd").withLocale(Locale.ROOT);
                    DateTimeFormatter iso = DateTimeFormatter.ISO_LOCAL_DATE;
                    SimpleDateFormat root = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
                    SimpleDateFormat us = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                    String s = DateFormat.getDateInstance(DateFormat.SHORT, Locale.ROOT).format(null);
                    DateTimeFormatter zh = DateTimeFormatter.ofPattern("yyyy年MM月dd日", Locale.CHINA);
                }
                """));
    }

    // ---------- JDK-008 ----------
    @Test
    void charsetDependentIoWithoutExplicitCharset_isP1() {
        List<Finding> findings = RuleTestKit.java("JDK-008", """
                package demo;
                import java.io.*;
                import java.nio.charset.Charset;
                public class Sample {
                    void io(byte[] bytes, String text, File file, InputStream in, OutputStream out, StringBuilder sb, char[] chars) throws Exception {
                        String s1 = new String(bytes);
                        String s2 = new String("literal");
                        String s3 = new String(sb);
                        String s4 = new String(chars);
                        byte[] b1 = text.getBytes();
                        Reader r = new FileReader(file);
                        Reader r2 = new FileReader(file, Charset.forName("GBK"));
                        Writer w = new FileWriter(file);
                        Writer w2 = new FileWriter(file, true);
                        Writer w3 = new FileWriter(file, Charset.forName("GBK"));
                        Reader r3 = new InputStreamReader(in);
                        Writer w4 = new OutputStreamWriter(out);
                        Reader r4 = new InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8);
                        Charset d = Charset.defaultCharset();
                        byte[] b2 = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                        String s5 = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
                    }
                }
                """);
        assertOnly(findings, "JDK-008", 8);
        assertEquals(List.of(6, 10, 11, 13, 14, 16, 17, 19), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(4).message().contains("(file, append) overload"), findings.get(4).message());
    }

    @Test
    void explicitCharsetsAndTextArguments_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-008", """
                package demo;
                import java.io.*;
                import java.nio.charset.Charset;
                import java.nio.charset.StandardCharsets;
                import java.nio.file.Files;
                import java.nio.file.Path;
                public class Sample {
                    void io(byte[] bytes, File file, InputStream in, Path path, StringBuilder sb, char[] chars, String text) throws Exception {
                        String s = new String(bytes, StandardCharsets.UTF_8);
                        String literal = new String("literal");
                        String fromBuilder = new String(sb);
                        String fromChars = new String(chars);
                        byte[] b = text.getBytes(StandardCharsets.UTF_8);
                        byte[] gbk = text.getBytes("GBK");
                        Reader r = new FileReader(file, StandardCharsets.UTF_8);
                        Writer w = new FileWriter(file, StandardCharsets.UTF_8);
                        Reader r2 = new InputStreamReader(in, StandardCharsets.ISO_8859_1);
                        String read = Files.readString(path);
                    }
                }
                """));
    }

    // ---------- JDK-014 ----------
    @Test
    void urlConstructors_areP1() {
        List<Finding> findings = RuleTestKit.java("JDK-014", """
                package demo;
                import java.net.URL;
                public class Sample {
                    Object a() throws Exception { return new URL("https://example.com/api"); }
                    Object b(String spec) throws Exception { return new java.net.URL(spec); }
                }
                """);
        assertOnly(findings, "JDK-014", 2);
        assertEquals(List.of(4, 5), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("URI.create(spec).toURL()"), findings.get(0).message());
    }

    @Test
    void uriCreateAndToUrl_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-014", """
                package demo;
                import java.net.URI;
                import java.net.URL;
                public class Sample {
                    URL a(String spec) { return URI.create(spec).toURL(); }
                    URI b(String spec) throws Exception { return new URI(spec); }
                    Object c(Object request) { return ((jakarta.servlet.http.HttpServletRequest) request).getRequestURL(); }
                }
                """));
    }

    // ---------- JDK-015 ----------
    @Test
    void nashornImportsAndJsEngineLookup_areP1() {
        List<Finding> findings = RuleTestKit.java("JDK-015", """
                package demo;
                import javax.script.ScriptEngineManager;
                import jdk.nashorn.api.scripting.JSObject;
                public class Sample {
                    Object eval() throws Exception {
                        Object engine = new ScriptEngineManager().getEngineByName("nashorn");
                        Object js = new ScriptEngineManager().getEngineByName("javascript");
                        Object py = new ScriptEngineManager().getEngineByName("python");
                        return engine == null ? js : py;
                    }
                }
                """);
        assertOnly(findings, "JDK-015", 3);
        assertEquals(List.of(3, 6, 7), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(1).message().contains("returns null"), findings.get(1).message());
    }

    @Test
    void graalJsAndOtherEngines_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-015", """
                package demo;
                import javax.script.ScriptEngine;
                import javax.script.ScriptEngineManager;
                public class Sample {
                    Object graal() { return new ScriptEngineManager().getEngineByName("graal.js"); }
                    ScriptEngine none() { return null; }
                }
                """));
    }

    // ---------- JDK-018 ----------
    @Test
    void sharedSimpleDateFormatsAndJavaUtilDate_areP2() {
        List<Finding> findings = RuleTestKit.java("JDK-018", """
                package demo;
                import java.text.SimpleDateFormat;
                import org.springframework.stereotype.Service;
                @Service
                public class Sample {
                    private static final SimpleDateFormat SHARED = new SimpleDateFormat("yyyy");
                    private SimpleDateFormat field = new SimpleDateFormat("yyyy");
                    String render() {
                        SimpleDateFormat local = new SimpleDateFormat("yyyy");
                        return local.format(new java.util.Date()) + SHARED.format(new Date(0L));
                    }
                }
                """);
        assertOnly(findings, "JDK-018", 3);
        assertEquals(List.of(6, 7, 10), lines(findings));
        assertEquals(Severity.P2, findings.get(0).severity());
        assertTrue(findings.get(1).message().contains("singleton bean field"), findings.get(1).message());
        assertTrue(findings.get(2).message().contains("java.util.Date"), findings.get(2).message());
    }

    @Test
    void javaTimeAndPerCallFormatters_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-018", """
                package demo;
                import java.text.SimpleDateFormat;
                import java.time.Instant;
                import java.time.LocalDate;
                import java.time.format.DateTimeFormatter;
                import org.springframework.stereotype.Service;
                @Service
                public class Sample {
                    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE;
                    String render() {
                        SimpleDateFormat local = new SimpleDateFormat("yyyy");
                        return local.format(java.sql.Date.valueOf(LocalDate.now())) + Instant.now() + ISO.format(LocalDate.now());
                    }
                }
                """));
        assertNone(RuleTestKit.java("JDK-018", """
                package demo;
                import java.text.SimpleDateFormat;
                public class Plain {
                    private SimpleDateFormat field = new SimpleDateFormat("yyyy");
                }
                """), "no Spring annotation: not a singleton bean");
    }
}
