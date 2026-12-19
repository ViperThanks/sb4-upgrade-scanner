package io.quietstack.sb4.render;

import io.quietstack.sb4.RepoRoot;
import io.quietstack.sb4.Scanner;
import io.quietstack.sb4.estimate.Estimator;
import io.quietstack.sb4.inventory.PomParser;
import io.quietstack.sb4.inventory.ProjectFacts;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.ScanProfile;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.model.SeverityCounts;
import io.quietstack.sb4.rules.RuleCatalog;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SARIF 2.1.0 structure (parsed back with a strict JSON reader), GitHub Code Scanning expectations, severity → level
 * mapping, relative URIs and the zero-findings case; the golden SARIF of every fixture is re-verified byte for byte.
 */
class SarifRendererTest {
    static final Instant FIXED = Instant.parse("2026-12-19T12:00:00Z");

    static ScanResult sample() {
        RuleInfo p0 = RuleCatalog.byId("SB4-003").info();
        RuleInfo p1 = RuleCatalog.byId("SB4-001").info();
        RuleInfo p2 = RuleCatalog.byId("SB4-026").info();
        List<Finding> findings = new ArrayList<>();
        findings.add(new Finding("F-00001", p0, Severity.P0, "pom.xml", 12, "<artifactId>spring-boot-starter-undertow</artifactId>", "undertow in profile"));
        findings.add(new Finding("F-00002", p1, Severity.P1, "src/main/java/com/example/My Orders.java", 7, "x", "renamed starter <&> \"quoted\""));
        findings.add(new Finding("F-00003", p1, Severity.P1, "src/main/java/com/example/A.java", 0, "", "project-level"));
        findings.add(new Finding("F-00004", p2, Severity.P2, "src/main/resources/application.yml", 0, "", "jpa property"));
        SeverityCounts counts = new SeverityCounts(findings);
        ProjectFacts facts = new ProjectFacts(List.of(PomParser.parse("pom.xml", "<project><artifactId>x</artifactId></project>")),
                List.of(), Set.of(), 2, 10, "src/main/resources/application.yml");
        return new ScanResult("sample", FIXED, "0.3.0", ScanProfile.ALL, 55, findings, counts, Estimator.estimate(findings, facts), facts);
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> run(String sarif) {
        Map<String, Object> root = TestJson.obj(TestJson.parse(sarif));
        return TestJson.obj(TestJson.array(root.get("runs")).get(0));
    }

    @Test
    void sarifSchemaVersionAndToolDriverAreValid() {
        Map<String, Object> root = TestJson.obj(TestJson.parse(SarifRenderer.render(sample())));
        assertEquals("https://json.schemastore.org/sarif-2.1.0.json", root.get("$schema"));
        assertEquals("2.1.0", root.get("version"));
        assertEquals(1, TestJson.array(root.get("runs")).size());
        Map<String, Object> run = TestJson.obj(TestJson.array(root.get("runs")).get(0));
        assertEquals("utf16CodeUnits", run.get("columnKind"), "GitHub rejects SARIF without columnKind");
        Map<String, Object> tool = TestJson.obj(run.get("tool"));
        Map<String, Object> driver = TestJson.obj(tool.get("driver"));
        assertEquals("sb4-upgrade-scanner", driver.get("name"));
        assertEquals("0.3.0", driver.get("version"));
        assertEquals("https://github.com/ViperThanks/sb4-upgrade-scanner", driver.get("informationUri"));
        assertTrue(driver.containsKey("rules"));
        List<Object> invocations = TestJson.array(run.get("invocations"));
        assertEquals(1, invocations.size());
        assertEquals(Boolean.TRUE, TestJson.obj(invocations.get(0)).get("executionSuccessful"));
        assertEquals(FIXED.toString(), TestJson.obj(invocations.get(0)).get("endTimeUtc"));
        assertEquals("all", TestJson.obj(TestJson.obj(invocations.get(0)).get("properties")).get("profile"));
        assertEquals(Map.of("%SRCROOT%", Map.of("uri", "file:///")), run.get("originalUriBaseIds"));
    }

    @Test
    void rulesCarryIdDescriptionsHelpAndDefaultLevel() {
        Map<String, Object> run = run(SarifRenderer.render(sample()));
        List<Object> rules = TestJson.array(TestJson.obj(TestJson.obj(run.get("tool")).get("driver")).get("rules"));
        assertEquals(3, rules.size(), "only rules that produced a finding are listed");
        Map<String, Object> undertow = TestJson.obj(rules.get(0));
        assertEquals("SB4-003", undertow.get("id"));
        assertEquals("starter-undertow-removed", undertow.get("name"));
        assertEquals(RuleCatalog.byId("SB4-003").info().title(), TestJson.obj(undertow.get("shortDescription")).get("text"));
        assertEquals(RuleCatalog.byId("SB4-003").info().remediation(), TestJson.obj(undertow.get("help")).get("text"));
        assertEquals(RuleCatalog.byId("SB4-003").info().reference(), undertow.get("helpUri"));
        assertEquals("error", TestJson.obj(undertow.get("defaultConfiguration")).get("level"), "P0 default → error");
        assertEquals("starters", TestJson.obj(undertow.get("properties")).get("category"));
        assertEquals(0.3, TestJson.obj(undertow.get("properties")).get("unitHours"));
        assertEquals("io.quietstack.sb4recipes.sb4-starters", TestJson.obj(undertow.get("properties")).get("openRewriteRecipe"));
        assertEquals("SB4-001", TestJson.obj(rules.get(1)).get("id"));
        assertEquals("warning", TestJson.obj(TestJson.obj(rules.get(1)).get("defaultConfiguration")).get("level"), "P1 default → warning");
        assertEquals("SB4-026", TestJson.obj(rules.get(2)).get("id"));
        assertEquals("note", TestJson.obj(TestJson.obj(rules.get(2)).get("defaultConfiguration")).get("level"), "P2 default → note");
        assertTrue(TestJson.obj(undertow.get("fullDescription")).get("text").toString().startsWith(RuleCatalog.byId("SB4-003").info().title() + ". "));
    }

    @Test
    void resultsUseTheFindingSeverityAndRelativeUris() {
        Map<String, Object> run = run(SarifRenderer.render(sample()));
        List<Object> results = TestJson.array(run.get("results"));
        assertEquals(4, results.size());
        Map<String, Object> first = TestJson.obj(results.get(0));
        assertEquals("SB4-003", first.get("ruleId"));
        assertEquals(0L, first.get("ruleIndex"));
        assertEquals("error", first.get("level"));
        assertEquals("undertow in profile", TestJson.obj(first.get("message")).get("text"));
        Map<String, Object> physical = physical(first);
        assertEquals("pom.xml", TestJson.obj(physical.get("artifactLocation")).get("uri"));
        assertEquals("%SRCROOT%", TestJson.obj(physical.get("artifactLocation")).get("uriBaseId"));
        assertEquals(12L, TestJson.obj(physical.get("region")).get("startLine"));
        assertEquals("SB4-003:pom.xml:12", TestJson.obj(first.get("partialFingerprints")).get(SarifRenderer.FINGERPRINT_KEY));

        Map<String, Object> second = TestJson.obj(results.get(1));
        assertEquals("warning", second.get("level"), "P1 → warning");
        assertEquals(1L, second.get("ruleIndex"), "ruleIndex points at driver.rules");
        assertEquals("src/main/java/com/example/My%20Orders.java", TestJson.obj(physical(second).get("artifactLocation")).get("uri"), "spaces are percent-encoded");
        assertEquals(7L, TestJson.obj(physical(second).get("region")).get("startLine"));
        assertEquals("renamed starter <&> \"quoted\"", TestJson.obj(second.get("message")).get("text"), "JSON round-trips the message");

        Map<String, Object> projectLevel = TestJson.obj(results.get(2));
        assertEquals(1L, TestJson.obj(physical(projectLevel).get("region")).get("startLine"), "project-level findings land on line 1");
        assertEquals("note", TestJson.obj(results.get(3)).get("level"), "P2 → note");
        assertEquals("src/main/resources/application.yml", TestJson.obj(physical(TestJson.obj(results.get(3))).get("artifactLocation")).get("uri"));
        for (Object result : results) {
            String uri = TestJson.obj(physical(TestJson.obj(result)).get("artifactLocation")).get("uri").toString();
            assertFalse(uri.startsWith("/"), "absolute path leaked: " + uri);
            assertFalse(uri.contains("\\"), "backslash in URI: " + uri);
            assertFalse(uri.contains(":"), "drive or scheme leaked: " + uri);
        }
    }

    @Test
    void severityLevelsAndUriEncoding() {
        assertEquals("error", SarifRenderer.level(Severity.P0));
        assertEquals("warning", SarifRenderer.level(Severity.P1));
        assertEquals("note", SarifRenderer.level(Severity.P2));
        assertEquals("a/b/c.java", SarifRenderer.uri("a/b/c.java"));
        assertEquals("src/caf%C3%A9/%C3%A9.java", SarifRenderer.uri("src/café/é.java"));
        assertEquals("a%2Fb.java".replace("%2F", "/"), SarifRenderer.uri("a/b.java"));
        assertEquals("x%23y%3Fz", SarifRenderer.uri("x#y?z"));
    }

    @Test
    void zeroFindingsProduceValidSarif() throws IOException {
        Path empty = Files.createTempDirectory("sb4-sarif-empty");
        ScanResult result = new Scanner(RuleCatalog.all(), Clock.fixed(FIXED, ZoneOffset.UTC)).scan(empty, "empty");
        String sarif = SarifRenderer.render(result);
        Map<String, Object> run = run(sarif);
        assertEquals(List.of(), run.get("results"));
        assertEquals(List.of(), TestJson.obj(TestJson.obj(run.get("tool")).get("driver")).get("rules"));
        assertEquals("2.1.0", TestJson.obj(TestJson.parse(sarif)).get("version"));
    }

    @Test
    void goldenSarifOfEveryFixtureMatchesTheCommittedFile() throws IOException {
        for (String[] fixture : new String[][] {{"boot32-vulnerable", "expected-output"}, {"jdk8-legacy-service", "expected-jdk8-output"}, {"gradle-boot3-service", "expected-gradle-output"}}) {
            Path sample = RepoRoot.locate().resolve("samples").resolve(fixture[0]);
            Path committed = RepoRoot.locate().resolve("samples").resolve(fixture[1]).resolve(ReportFormat.SARIF.fileName());
            assertTrue(Files.exists(committed), "golden SARIF missing: " + committed);
            ScanResult scan = new Scanner(RuleCatalog.all(), Clock.fixed(FIXED, ZoneOffset.UTC)).scan(sample, "samples/" + fixture[0]);
            String fresh = SarifRenderer.render(scan);
            String expected = Files.readString(committed, StandardCharsets.UTF_8);
            assertEquals(stripVolatile(expected), stripVolatile(fresh), fixture[0]);
            Map<String, Object> run = run(expected);
            List<Object> results = TestJson.array(run.get("results"));
            assertEquals(scan.findings().size(), results.size());
            assertEquals(scan.findings().stream().map(f -> f.rule().id()).distinct().count(),
                    TestJson.array(TestJson.obj(TestJson.obj(run.get("tool")).get("driver")).get("rules")).size());
            for (Object result : results) {
                String uri = TestJson.obj(physical(TestJson.obj(result)).get("artifactLocation")).get("uri").toString();
                assertTrue(Files.exists(sample.resolve(uri)), "SARIF uri must resolve inside the fixture: " + uri);
                assertTrue(Long.parseLong(TestJson.obj(physical(TestJson.obj(result)).get("region")).get("startLine").toString()) >= 1);
            }
        }
    }

    static Map<String, Object> physical(Map<String, Object> result) {
        return TestJson.obj(TestJson.obj(TestJson.array(result.get("locations")).get(0)).get("physicalLocation"));
    }

    static String stripVolatile(String sarif) {
        return sarif.replaceAll("\"endTimeUtc\": \"[^\"]*\"", "\"endTimeUtc\": \"<ignored>\"");
    }
}
