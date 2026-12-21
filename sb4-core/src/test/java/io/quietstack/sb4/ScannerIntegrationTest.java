package io.quietstack.sb4;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.ScanProfile;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.render.HtmlRenderer;
import io.quietstack.sb4.render.JsonRenderer;
import io.quietstack.sb4.render.MarkdownRenderer;
import io.quietstack.sb4.render.ReportFormat;
import io.quietstack.sb4.rules.RuleCatalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests against the golden fixture {@code samples/boot32-vulnerable} and the committed
 * {@code samples/expected-output/}. The expected-output files are produced by the built CLI jar and must
 * match a fresh scan byte-for-byte (ignoring the timestamp), so any rule change that alters the sample
 * output fails here until the golden files are regenerated.
 */
class ScannerIntegrationTest {
    static final Path REPO_ROOT = RepoRoot.locate();
    static final Path SAMPLE = REPO_ROOT.resolve("samples/boot32-vulnerable");
    static final Path EXPECTED = REPO_ROOT.resolve("samples/expected-output");
    static final String DISPLAY_TARGET = "samples/boot32-vulnerable";
    static final Instant FIXED_INSTANT = Instant.parse("2026-12-19T12:00:00Z");

    @Test
    void goldenSampleProducesDeterministicFindings() throws IOException {
        ScanResult result = new Scanner(RuleCatalog.all(), Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC)).scan(SAMPLE, DISPLAY_TARGET);

        Map<String, Integer> perRule = new LinkedHashMap<>();
        for (Finding finding : result.findings()) {
            perRule.merge(finding.rule().id(), 1, Integer::sum);
        }
        // pinned counts: one assertion per rule family the fixture exercises
        assertEquals(1, perRule.get("SB4-003"), "undertow starter in profile");
        assertEquals(7, perRule.get("SB4-008"), "Jackson 2 imports");
        assertEquals(1, perRule.get("SB4-009"), "new ObjectMapper()");
        assertEquals(8, perRule.get("SB4-010"), "Jackson 2 Spring bridge types + ObjectMapper beans");
        assertEquals(4, perRule.get("SB4-013"), "mutable ObjectMapper calls");
        assertEquals(3, perRule.get("SB4-014"), "checked Jackson exceptions");
        assertEquals(2, perRule.get("SB4-035"), "enum feature constants");
        assertEquals(5, perRule.get("SB4-015"), "@MockBean sites");
        assertEquals(2, perRule.get("SB4-016"), "@SpyBean sites");
        assertEquals(2, perRule.get("SB4-005"), "JsonPath usage without dependency");
        assertEquals(6, perRule.get("SB4-019"), "and() chains");
        assertEquals(2, perRule.get("SB4-020"), "WebSecurityConfigurerAdapter import + extends");
        assertEquals(4, perRule.get("SB4-021"), "no-arg configurer chaining");
        assertEquals(1, perRule.get("SB4-007"), "JacksonAutoConfiguration import moved");
        assertEquals(2, perRule.get("SB4-006"), "actuator health imports");
        assertEquals(2, perRule.get("SB4-025"), "@Type(type=...) and doWork");
        assertEquals(3, perRule.get("SB4-026"), "deprecated JPA properties");
        assertEquals(8, perRule.get("SB4-027"), "moved/removed Boot 4 properties");
        assertEquals(1, perRule.get("SB4-028"), "VT enabled without pool size");
        assertEquals(3, perRule.get("SB4-029"), "synchronized method + block + allow-pool-suspension");
        assertEquals(3, perRule.get("SB4-030"), "ThreadLocal set/remove, static SimpleDateFormat, MDC.put");
        assertEquals(2, perRule.get("SB4-031"), "fixed platform pool + task.execution.pool.size");
        assertEquals(1, perRule.get("SB4-036"), "@Transactional InventoryClient.stock calls RestTemplate");
        assertEquals(1, perRule.get("SB4-037"), "data-jpa without spring.jpa.open-in-view=false");
        assertEquals(1, perRule.get("SB4-034"), "direct spring-boot-autoconfigure dependency");
        assertEquals(1, perRule.get("SB4-001"), "starter-web rename");
        assertEquals(1, perRule.get("SB4-002"), "starter-json rename");
        assertEquals(1, perRule.get("SB4-012"), "Jackson 3 property ordering");
        assertEquals(3, perRule.get("SB4-023"), "AntPathRequestMatcher/MvcRequestMatcher usages");
        assertEquals(2, perRule.get("SB4-017"), "authorizeRequests");
        assertEquals(3, perRule.get("SB4-018"), "antMatchers/mvcMatchers");
        assertEquals(2, perRule.get("SB4-022"), "ignoringAntMatchers");
        assertEquals(2, perRule.get("SB4-011"), "JavaTimeModule usages");
        assertEquals(2, perRule.get("JDK-007"), "SimpleDateFormat without an explicit locale (CLDR shift)");
        assertEquals(2, perRule.get("JDK-018"), "static SimpleDateFormat + java.util.Date");
        // rules that must stay silent on this fixture
        assertFalse(perRule.containsKey("SB4-004"), "no hateoas starter in the fixture");
        assertFalse(perRule.containsKey("SB4-024"), "no javax.* remnants");
        assertFalse(perRule.containsKey("SB4-032"), "Boot parent enables -parameters");
        assertFalse(perRule.containsKey("SB4-033"), "no Framework 7 removals");
        assertFalse(perRule.containsKey("JDK-001"), "no spring.factories in the fixture");
        assertFalse(perRule.containsKey("JDK-002"), "no Dockerfile or launch script");
        assertFalse(perRule.containsKey("JDK-019"), "Boot parent manages current plugins, release 17");
        assertTrue(result.findings().stream().anyMatch(f -> f.rule().id().equals("SB4-036") && f.line() == 17
                && f.file().equals("src/main/java/com/example/orders/service/InventoryClient.java")));
        assertEquals(94, result.findings().size(), "total findings on the golden sample (88 Boot 4 + 2 new + 4 JDK)");
        assertEquals(37, result.counts().get(Severity.P0));
        assertEquals(47, result.counts().get(Severity.P1));
        assertEquals(10, result.counts().get(Severity.P2));
        assertEquals(57, result.ruleCount());
        assertEquals(ScanProfile.ALL, result.profile());

        // deterministic ordering and numbering
        List<Finding> findings = result.findings();
        for (int i = 1; i < findings.size(); i++) {
            Finding previous = findings.get(i - 1);
            Finding current = findings.get(i);
            assertTrue(previous.severity().rank() <= current.severity().rank());
            assertEquals(String.format("F-%05d", i + 1), current.id());
        }
        assertTrue(result.estimate().personDaysMostLikely() > 0);
        assertTrue(result.estimate().regressionGuards() > 0);
        assertEquals("3.2.12", result.facts().bootParentVersion());
        assertEquals("17", result.facts().javaRelease());
        assertTrue(result.facts().virtualThreadsEnabled());
        assertTrue(result.facts().usesJdbc());
        assertEquals(1, result.facts().moduleCount());
    }

    @Test
    void findingsSortBySeverityThenRuleThenFileThenLine() throws IOException {
        ScanResult result = new Scanner(RuleCatalog.all(), Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC)).scan(SAMPLE, DISPLAY_TARGET);
        List<Finding> sorted = new ArrayList<>(result.findings());
        Comparator<Finding> expected = Comparator.comparingInt((Finding f) -> f.severity().rank())
                .thenComparing(f -> f.rule().id()).thenComparing(Finding::file).thenComparingInt(Finding::line).thenComparing(Finding::message);
        List<Finding> copy = new ArrayList<>(sorted);
        copy.sort(expected);
        assertEquals(copy, sorted);
        assertEquals("F-00001", sorted.get(0).id());
        assertEquals(Severity.P0, sorted.get(0).severity());
    }

    @Test
    void renderedOutputsAreNonEmptyAndSelfContained() throws IOException {
        ScanResult result = new Scanner(RuleCatalog.all(), Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC)).scan(SAMPLE, DISPLAY_TARGET);
        String json = JsonRenderer.render(result);
        String md = MarkdownRenderer.executiveSummary(result);
        String html = HtmlRenderer.render(result);
        assertTrue(json.contains("\"schema\": \"sb4-scan/v1\""));
        assertTrue(json.contains("\"ruleId\": \"SB4-008\""));
        assertTrue(json.contains("\"remediation\""));
        assertTrue(md.contains("# Executive Summary"));
        assertTrue(md.contains("## Remediation waves"));
        assertTrue(md.contains("person-days"));
        assertTrue(html.contains("<!doctype html>"));
        assertTrue(html.contains("const FINDINGS = ["));
        assertFalse(html.contains("http://") && html.contains("src=\"http"), "no external script sources");
        assertFalse(html.contains("cdn."), "no CDN dependency");
        // every finding path is relative, never absolute
        for (Finding finding : result.findings()) {
            assertFalse(finding.file().startsWith("/"), "absolute path leaked: " + finding.file());
        }
    }

    @Test
    void sb4ProfileReproducesTheBoot4OnlyNumbersAndJdkProfileOnlyJdkRules() throws IOException {
        Scanner scanner = new Scanner(RuleCatalog.all(), Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        ScanResult sb4 = scanner.scan(SAMPLE, DISPLAY_TARGET, ScanProfile.SB4);
        assertEquals(90, sb4.findings().size());
        assertEquals(37, sb4.counts().get(Severity.P0));
        assertEquals(45, sb4.counts().get(Severity.P1));
        assertEquals(8, sb4.counts().get(Severity.P2));
        assertEquals(37, sb4.ruleCount());
        assertEquals(ScanProfile.SB4, sb4.profile());
        for (Finding finding : sb4.findings()) {
            assertTrue(finding.rule().id().startsWith("SB4-"), finding.rule().id());
        }

        ScanResult jdk = scanner.scan(SAMPLE, DISPLAY_TARGET, ScanProfile.JDK8_TO_25);
        assertEquals(4, jdk.findings().size());
        assertEquals(20, jdk.ruleCount());
        assertEquals(0, jdk.counts().get(Severity.P0));
        assertEquals(2, jdk.counts().get(Severity.P1));
        assertEquals(2, jdk.counts().get(Severity.P2));
        for (Finding finding : jdk.findings()) {
            assertTrue(finding.rule().id().startsWith("JDK-"), finding.rule().id());
        }
    }

    @Test
    void goldenJsonMatchesCommittedExpectedOutput() throws IOException {
        Path expectedJson = EXPECTED.resolve("findings.json");
        assertTrue(Files.exists(expectedJson), "golden findings.json missing; regenerate with the CLI jar");
        String fresh = JsonRenderer.render(new Scanner(RuleCatalog.all(), Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC)).scan(SAMPLE, DISPLAY_TARGET));
        String committed = Files.readString(expectedJson, StandardCharsets.UTF_8);
        assertEquals(stripVolatile(committed), stripVolatile(fresh));
    }

    @Test
    void scanIsDeterministicAcrossRuns() throws IOException {
        Scanner scanner = new Scanner(RuleCatalog.all(), Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        String first = JsonRenderer.render(scanner.scan(SAMPLE, DISPLAY_TARGET));
        String second = JsonRenderer.render(scanner.scan(SAMPLE, DISPLAY_TARGET));
        assertEquals(first, second);
    }

    @Test
    void scansEmptyDirectoryWithoutError() throws IOException {
        Path empty = Files.createTempDirectory("sb4-empty");
        ScanResult result = new Scanner().scan(empty, "empty");
        assertTrue(result.findings().isEmpty());
        assertEquals(0, result.counts().total());
    }

    @Test
    void reportFormatParsing() {
        assertEquals(List.of(ReportFormat.JSON), ReportFormat.parse("json"));
        assertEquals(List.of(ReportFormat.JSON, ReportFormat.HTML), ReportFormat.parse("json, html"));
        assertEquals(List.of(ReportFormat.JSON, ReportFormat.MD, ReportFormat.HTML, ReportFormat.SARIF), ReportFormat.parse(""));
        assertEquals(ReportFormat.SARIF, ReportFormat.fromId("SARIF"));
    }

    private static String stripVolatile(String json) {
        return json.replaceAll("\"generatedAt\": \"[^\"]*\"", "\"generatedAt\": \"<ignored>\"")
                .replaceAll("\"toolVersion\": \"[^\"]*\"", "\"toolVersion\": \"<ignored>\"")
                .replaceAll("\"target\": \"[^\"]*\"", "\"target\": \"<ignored>\"")
                .replaceAll("\"linesScanned\": \\d+", "\"linesScanned\": <ignored>");
    }
}
