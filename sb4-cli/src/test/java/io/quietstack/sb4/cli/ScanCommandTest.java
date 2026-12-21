package io.quietstack.sb4.cli;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** End-to-end runs of the scan command through picocli (no jar), against both golden fixtures. */
class ScanCommandTest {

    static final Path SAMPLE = RepoPaths.locate().resolve("samples/boot32-vulnerable");
    static final Path LEGACY = RepoPaths.locate().resolve("samples/jdk8-legacy-service");
    static final Path GRADLE = RepoPaths.locate().resolve("samples/gradle-boot3-service");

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
        assertTrue(lines.get(0).startsWith("sb4scan 0.3.1: 94 findings (P0=37 P1=47 P2=10) in " + SAMPLE + " [profile=all]"), lines.get(0));
        assertTrue(lines.get(0).contains("person-days"));
        assertTrue(lines.get(0).endsWith("rules=57"), lines.get(0));
        assertTrue(Files.readString(out.resolve("findings.json"), StandardCharsets.UTF_8).contains("\"total\": 94"));
        assertTrue(Files.readString(out.resolve("executive-summary.md"), StandardCharsets.UTF_8).contains("## Verdict"));
        assertTrue(Files.readString(out.resolve("report.html"), StandardCharsets.UTF_8).contains("const FINDINGS = ["));
        assertTrue(Files.readString(out.resolve("findings.md"), StandardCharsets.UTF_8).contains("### F-00094"));
    }

    @Test
    void profileSelectsTheRuleFamily() throws Exception {
        Path out = Files.createTempDirectory("sb4-scan-profile");
        StringWriter sb4 = new StringWriter();
        assertEquals(0, scan(out, sb4, new StringWriter(), "--profile", "sb4", "--quiet"));
        assertTrue(sb4.toString().startsWith("sb4scan 0.3.1: 90 findings (P0=37 P1=45 P2=8) in " + SAMPLE + " [profile=sb4]"), sb4.toString());
        assertTrue(sb4.toString().trim().endsWith("rules=37"), sb4.toString());
        String sb4Json = Files.readString(out.resolve("findings.json"), StandardCharsets.UTF_8);
        assertTrue(sb4Json.contains("\"profile\": \"sb4\""));
        assertFalse(sb4Json.contains("JDK-"), "focused Boot 4 profile must not emit JDK findings");

        StringWriter jdk = new StringWriter();
        assertEquals(0, scan(LEGACY, out, jdk, new StringWriter(), "--profile", "jdk8-to-25", "--quiet"));
        assertTrue(jdk.toString().startsWith("sb4scan 0.3.1: 103 findings (P0=45 P1=50 P2=8) in " + LEGACY + " [profile=jdk8-to-25]"), jdk.toString());
        assertTrue(jdk.toString().trim().endsWith("rules=20"), jdk.toString());
        String jdkJson = Files.readString(out.resolve("findings.json"), StandardCharsets.UTF_8);
        assertTrue(jdkJson.contains("\"profile\": \"jdk8-to-25\""));
        assertFalse(jdkJson.contains("\"ruleId\": \"SB4-"), "focused JDK profile must not emit Boot 4 findings");

        StringWriter all = new StringWriter();
        assertEquals(0, scan(LEGACY, out, all, new StringWriter(), "--quiet"));
        assertTrue(all.toString().startsWith("sb4scan 0.3.1: 118 findings (P0=47 P1=59 P2=12) in " + LEGACY + " [profile=all]"), all.toString());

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
    void sarifFormatWritesGitHubCodeScanningOutput() throws Exception {
        Path out = Files.createTempDirectory("sb4-scan-sarif");
        StringWriter stdout = new StringWriter();
        assertEquals(0, scan(out, stdout, new StringWriter(), "--format", "sarif"));
        assertTrue(Files.exists(out.resolve("sb4-findings.sarif")));
        assertFalse(Files.exists(out.resolve("findings.json")));
        assertTrue(stdout.toString().contains("wrote " + out.resolve("sb4-findings.sarif")));
        String sarif = Files.readString(out.resolve("sb4-findings.sarif"), StandardCharsets.UTF_8);
        Map<String, Object> root = TestJson.obj(TestJson.parse(sarif));
        assertEquals("2.1.0", root.get("version"));
        assertEquals("https://json.schemastore.org/sarif-2.1.0.json", root.get("$schema"));
        Map<String, Object> run = TestJson.obj(TestJson.array(root.get("runs")).get(0));
        List<Object> results = TestJson.array(run.get("results"));
        List<Object> rules = TestJson.array(TestJson.obj(TestJson.obj(run.get("tool")).get("driver")).get("rules"));
        assertEquals(94, results.size(), "one result per finding");
        assertEquals("sb4-upgrade-scanner", TestJson.obj(TestJson.obj(run.get("tool")).get("driver")).get("name"));
        assertEquals("0.3.1", TestJson.obj(TestJson.obj(run.get("tool")).get("driver")).get("version"));
        assertTrue(rules.size() > 10, "every triggered rule is described");
        List<String> ruleIds = new java.util.ArrayList<>();
        for (Object rule : rules) {
            ruleIds.add(TestJson.obj(rule).get("id").toString());
            assertTrue(TestJson.obj(rule).containsKey("shortDescription"));
            assertTrue(TestJson.obj(rule).containsKey("help"));
            assertTrue(List.of("error", "warning", "note").contains(TestJson.obj(TestJson.obj(rule).get("defaultConfiguration")).get("level")));
        }
        for (Object result : results) {
            Map<String, Object> r = TestJson.obj(result);
            assertTrue(ruleIds.contains(r.get("ruleId").toString()), "ruleId " + r.get("ruleId") + " must be declared in driver.rules");
            assertEquals(ruleIds.indexOf(r.get("ruleId")), ((Long) r.get("ruleIndex")).intValue());
            String uri = TestJson.obj(TestJson.obj(TestJson.obj(TestJson.array(r.get("locations")).get(0)).get("physicalLocation")).get("artifactLocation")).get("uri").toString();
            assertFalse(uri.startsWith("/"), "absolute path leaked: " + uri);
            assertFalse(uri.contains("\\"), "backslash leaked: " + uri);
            assertTrue(Files.exists(SAMPLE.resolve(uri)), "uri resolves inside the scanned project: " + uri);
            assertTrue(List.of("error", "warning", "note").contains(r.get("level")));
            assertTrue(((Long) TestJson.obj(TestJson.obj(TestJson.obj(TestJson.array(r.get("locations")).get(0)).get("physicalLocation")).get("region")).get("startLine")) >= 1);
        }
        assertEquals("sb4scan 0.3.1: 94 findings (P0=37 P1=47 P2=10) in " + SAMPLE + " [profile=all]", stdout.toString().lines().toList().get(0).substring(0, ("sb4scan 0.3.1: 94 findings (P0=37 P1=47 P2=10) in " + SAMPLE + " [profile=all]").length()));
    }

    @Test
    void sarifIsEmptyButValidForAProjectWithoutFindings() throws Exception {
        Path empty = Files.createTempDirectory("sb4-scan-empty");
        Path out = Files.createTempDirectory("sb4-scan-empty-out");
        StringWriter stdout = new StringWriter();
        assertEquals(0, scan(empty, out, stdout, new StringWriter(), "--format", "sarif", "--quiet"));
        String sarif = Files.readString(out.resolve("sb4-findings.sarif"), StandardCharsets.UTF_8);
        Map<String, Object> run = TestJson.obj(TestJson.array(TestJson.obj(TestJson.parse(sarif)).get("runs")).get(0));
        assertEquals(List.of(), run.get("results"));
        assertEquals(List.of(), TestJson.obj(TestJson.obj(run.get("tool")).get("driver")).get("rules"));
        assertTrue(stdout.toString().contains("0 findings (P0=0 P1=0 P2=0)"));
    }

    @Test
    void gradleFixtureScansThroughTheCliWithEveryFormat() throws Exception {
        Path out = Files.createTempDirectory("sb4-scan-gradle");
        StringWriter stdout = new StringWriter();
        assertEquals(0, scan(GRADLE, out, stdout, new StringWriter(), "--format", "json,md,html,sarif"));
        assertTrue(stdout.toString().startsWith("sb4scan 0.3.1: 49 findings (P0=20 P1=24 P2=5) in " + GRADLE + " [profile=all]"), stdout.toString());
        assertTrue(stdout.toString().contains("rules=57"), stdout.toString());
        assertTrue(stdout.toString().contains("P0 SB4-003 starter-undertow-removed ×1"), stdout.toString());
        for (String file : List.of("findings.json", "executive-summary.md", "findings.md", "report.html", "sb4-findings.sarif")) {
            assertTrue(Files.exists(out.resolve(file)), file);
            assertTrue(stdout.toString().contains("wrote " + out.resolve(file)), file);
        }
        String json = Files.readString(out.resolve("findings.json"), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"file\": \"build.gradle.kts\""), "Gradle findings carry the build file path");
        assertTrue(json.contains("\"bootParentVersion\": \"3.2.12\""), "the Boot plugin version");
        assertTrue(json.contains("\"javaRelease\": \"17\""));
        String sarif = Files.readString(out.resolve("sb4-findings.sarif"), StandardCharsets.UTF_8);
        assertTrue(sarif.contains("\"uri\": \"build.gradle.kts\""));
        assertTrue(sarif.contains("\"uri\": \"gradle/libs.versions.toml\"") == false, "no finding points at the catalog");
        assertEquals(2, scan(GRADLE, out, new StringWriter(), new StringWriter(), "--fail-on", "P0", "--format", "json", "--quiet"), "P0 blockers gate the Gradle project too");

        StringWriter sb4 = new StringWriter();
        assertEquals(0, scan(GRADLE, out, sb4, new StringWriter(), "--profile", "sb4", "--format", "json", "--quiet"));
        assertTrue(sb4.toString().startsWith("sb4scan 0.3.1: 33 findings (P0=15 P1=16 P2=2) in " + GRADLE), sb4.toString());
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
        assertTrue(err.toString().contains("sarif"), "the error names the new format");
        assertEquals(1, scan(out, new StringWriter(), err, "--fail-on", "P9"));
        assertTrue(err.toString().contains("Unknown severity"));

        int missing = new CommandLine(new Sb4Cli()).setOut(new PrintWriter(new StringWriter()))
                .setErr(new PrintWriter(err, true)).execute("scan", out.resolve("does-not-exist").toString());
        assertEquals(1, missing);
        assertTrue(err.toString().contains("not a directory"));
    }

    @Test
    void latin1AndUnreadableFilesNeverAbortTheScan() throws Exception {
        Path project = Files.createTempDirectory("sb4-edge");
        Files.createDirectories(project.resolve("src/main/resources"));
        Files.write(project.resolve("src/main/resources/application.properties"),
                "# Caf\u00e9\nspring.mvc.static-path-pattern=/static/**\n".getBytes(StandardCharsets.ISO_8859_1));
        Files.write(project.resolve("pom.xml"), ("<project><dependencies><dependency><groupId>org.springframework.boot</groupId>"
                + "<artifactId>spring-boot-starter-undertow</artifactId></dependency></dependencies></project>\n").getBytes(StandardCharsets.UTF_8));
        Path out = Files.createTempDirectory("sb4-edge-out");
        StringWriter stdout = new StringWriter();
        StringWriter stderr = new StringWriter();
        int code = scan(project, out, stdout, stderr, "--fail-on", "P1");
        assertEquals(2, code, "P0/P1 findings with --fail-on P1 exit 2; a Latin-1 file is not a fatal error");
        assertTrue(stdout.toString().startsWith("sb4scan 0.3.1: 2 findings (P0=1 P1=1 P2=0)"), stdout.toString());
        assertEquals("", stderr.toString().trim(), "nothing to warn about in a readable tree");

        Path locked = Files.createDirectories(project.resolve("locked"));
        Path lockedPom = Files.write(locked.resolve("pom.xml"), "<project/>".getBytes(StandardCharsets.UTF_8));
        locked.toFile().setReadable(false, false);
        locked.toFile().setExecutable(false, false);
        try {
            Assumptions.assumeTrue(!Files.isReadable(lockedPom), "permission bits are enforced for this user (root bypasses them)");
            StringWriter stderr2 = new StringWriter();
            StringWriter stdout2 = new StringWriter();
            int second = scan(project, out, stdout2, stderr2, "--fail-on", "P1", "--quiet");
            assertEquals(2, second, "the unreadable directory is skipped, the scan result is unchanged");
            assertTrue(stdout2.toString().startsWith("sb4scan 0.3.1: 2 findings"), stdout2.toString());
            assertEquals("warning: could not read locked (AccessDeniedException); skipped", stderr2.toString().lines().toList().get(0));
            assertEquals(1, stderr2.toString().lines().count(), stderr2.toString());
        } finally {
            locked.toFile().setReadable(true, false);
            locked.toFile().setExecutable(true, false);
        }
    }

    @Test
    void overflowingVersionNumbersDoNotAbortTheScanOrPrintAStackTrace() throws Exception {
        Path project = Files.createTempDirectory("sb4-overflow");
        Files.writeString(project.resolve("pom.xml"),
                "<project><properties><java.version>99999999999</java.version></properties></project>\n");
        Files.writeString(project.resolve("build.gradle"), "java { toolchain { languageVersion = JavaLanguageVersion.of(99999999999) } }\n");
        Files.writeString(project.resolve("Dockerfile"), "FROM openjdk:8u212-jre-alpine\n");
        Path out = Files.createTempDirectory("sb4-overflow-out");
        StringWriter stdout = new StringWriter();
        StringWriter stderr = new StringWriter();
        int code = scan(project, out, stdout, stderr, "--format", "json,md,html,sarif");
        assertEquals(0, code, "overflowing version pins are treated as unknown, not fatal: " + stderr);
        assertTrue(stdout.toString().startsWith("sb4scan 0.3.1: 1 findings (P0=0 P1=1 P2=0)"), stdout.toString());
        assertEquals("", stderr.toString().trim());
        assertTrue(Files.exists(out.resolve("findings.json")));
        assertTrue(Files.readString(out.resolve("findings.json"), StandardCharsets.UTF_8).contains("JDK-019"));
    }

}
