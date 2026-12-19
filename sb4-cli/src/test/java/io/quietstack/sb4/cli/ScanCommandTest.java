package io.quietstack.sb4.cli;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** End-to-end runs of the scan command through picocli (no jar), against both golden fixtures. */
class ScanCommandTest {

    static final Path SAMPLE = RepoPaths.locate().resolve("samples/boot32-vulnerable");
    static final Path LEGACY = RepoPaths.locate().resolve("samples/jdk8-legacy-service");

    static int scan(Path target, Path out, StringWriter stdout, StringWriter stderr, String... extra) {
        List<String> args = new java.util.ArrayList<>(List.of("scan", target.toString(), "--out", out.toString()));
        args.addAll(List.of(extra));
        return new CommandLine(new Sb4Cli()).setOut(new PrintWriter(stdout, true)).setErr(new PrintWriter(stderr, true))
                .execute(args.toArray(new String[0]));
    }

    static int scan(Path out, StringWriter stdout, StringWriter stderr, String... extra) {
        return scan(SAMPLE, out, stdout, stderr, extra);
    }

    @Test
    void scanWritesAllThreeReportsAndSummarizes() throws Exception {
        Path out = Files.createTempDirectory("sb4-scan");
        StringWriter outText = new StringWriter();
        int code = scan(out, outText, new StringWriter());
        assertEquals(0, code);
        List<String> lines = outText.toString().lines().toList();
        assertTrue(lines.get(0).startsWith("sb4scan 0.2.0: 92 findings (P0=37 P1=46 P2=9) in " + SAMPLE + " [profile=all]"), lines.get(0));
        assertTrue(lines.get(0).contains("person-days"));
        assertTrue(lines.get(0).endsWith("rules=55"), lines.get(0));
        assertTrue(Files.readString(out.resolve("findings.json"), StandardCharsets.UTF_8).contains("\"total\": 92"));
        assertTrue(Files.readString(out.resolve("executive-summary.md"), StandardCharsets.UTF_8).contains("## Verdict"));
        assertTrue(Files.readString(out.resolve("report.html"), StandardCharsets.UTF_8).contains("const FINDINGS = ["));
        assertTrue(Files.readString(out.resolve("findings.md"), StandardCharsets.UTF_8).contains("### F-00092"));
    }

    @Test
    void profileSelectsTheRuleFamily() throws Exception {
        Path out = Files.createTempDirectory("sb4-scan-profile");
        StringWriter sb4 = new StringWriter();
        assertEquals(0, scan(out, sb4, new StringWriter(), "--profile", "sb4", "--quiet"));
        assertTrue(sb4.toString().startsWith("sb4scan 0.2.0: 88 findings (P0=37 P1=44 P2=7) in " + SAMPLE + " [profile=sb4]"), sb4.toString());
        assertTrue(sb4.toString().trim().endsWith("rules=35"), sb4.toString());
        String sb4Json = Files.readString(out.resolve("findings.json"), StandardCharsets.UTF_8);
        assertTrue(sb4Json.contains("\"profile\": \"sb4\""));
        assertFalse(sb4Json.contains("JDK-"), "focused Boot 4 profile must not emit JDK findings");

        StringWriter jdk = new StringWriter();
        assertEquals(0, scan(LEGACY, out, jdk, new StringWriter(), "--profile", "jdk8-to-25", "--quiet"));
        assertTrue(jdk.toString().startsWith("sb4scan 0.2.0: 103 findings (P0=45 P1=50 P2=8) in " + LEGACY + " [profile=jdk8-to-25]"), jdk.toString());
        assertTrue(jdk.toString().trim().endsWith("rules=20"), jdk.toString());
        String jdkJson = Files.readString(out.resolve("findings.json"), StandardCharsets.UTF_8);
        assertTrue(jdkJson.contains("\"profile\": \"jdk8-to-25\""));
        assertFalse(jdkJson.contains("\"ruleId\": \"SB4-"), "focused JDK profile must not emit Boot 4 findings");

        StringWriter all = new StringWriter();
        assertEquals(0, scan(LEGACY, out, all, new StringWriter(), "--quiet"));
        assertTrue(all.toString().startsWith("sb4scan 0.2.0: 117 findings (P0=47 P1=59 P2=11) in " + LEGACY + " [profile=all]"), all.toString());

        StringWriter err = new StringWriter();
        assertEquals(1, scan(out, new StringWriter(), err, "--profile", "jdk", "--format", "json"));
        assertTrue(err.toString().contains("Unknown profile 'jdk'"), err.toString());
    }

    @Test
    void formatSelectsOutputs() throws Exception {
        Path out = Files.createTempDirectory("sb4-scan-json");
        assertEquals(0, scan(out, new StringWriter(), new StringWriter(), "--format", "json"));
        assertTrue(Files.exists(out.resolve("findings.json")));
        assertFalse(Files.exists(out.resolve("executive-summary.md")));
        assertFalse(Files.exists(out.resolve("report.html")));

        Path htmlOnly = Files.createTempDirectory("sb4-scan-html");
        assertEquals(0, scan(htmlOnly, new StringWriter(), new StringWriter(), "-f", "html", "--quiet"));
        assertTrue(Files.exists(htmlOnly.resolve("report.html")));
        assertFalse(Files.exists(htmlOnly.resolve("findings.json")));
    }

    @Test
    void failOnThresholdReturnsTwoAndInvalidInputReturnsOne() throws Exception {
        Path out = Files.createTempDirectory("sb4-scan-fail");
        StringWriter stdout = new StringWriter();
        assertEquals(2, scan(out, stdout, new StringWriter(), "--fail-on", "P0", "--format", "json"));
        assertTrue(stdout.toString().contains("fail-on threshold P0 met; exiting 2"));
        assertEquals(2, scan(out, new StringWriter(), new StringWriter(), "--fail-on", "P2", "--format", "json"), "P2 threshold is met too");

        StringWriter err = new StringWriter();
        assertEquals(1, scan(out, new StringWriter(), err, "--format", "xml"));
        assertTrue(err.toString().contains("Unknown format"));
        assertEquals(1, scan(out, new StringWriter(), err, "--fail-on", "P9"));
        assertTrue(err.toString().contains("Unknown severity"));

        int missing = new CommandLine(new Sb4Cli()).setOut(new PrintWriter(new StringWriter()))
                .setErr(new PrintWriter(err, true)).execute("scan", out.resolve("does-not-exist").toString());
        assertEquals(1, missing);
        assertTrue(err.toString().contains("not a directory"));
    }
}
