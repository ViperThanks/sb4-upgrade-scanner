package io.quietstack.sb4;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.ScanProfile;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.render.JsonRenderer;
import io.quietstack.sb4.render.MarkdownRenderer;
import io.quietstack.sb4.render.ReportFormat;
import io.quietstack.sb4.render.SarifRenderer;
import io.quietstack.sb4.rules.RuleCatalog;
import io.quietstack.sb4.source.FileKind;
import io.quietstack.sb4.source.ProjectLoader;
import io.quietstack.sb4.source.ProjectScan;
import io.quietstack.sb4.source.SourceFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests against the third golden fixture {@code samples/gradle-boot3-service} (a Boot 3.2 service on
 * the Gradle Kotlin DSL with a version catalog) and its committed {@code samples/expected-gradle-output/}. The
 * POM rules fire on {@code build.gradle.kts} with exact line numbers, Gradle facts (plugin version, toolchain,
 * {@code -parameters}) flow into the project facts, and the JSON / SARIF output matches the committed files byte
 * for byte (ignoring the timestamp).
 */
class GradleGoldenSampleTest {
    static final Path REPO_ROOT = RepoRoot.locate();
    static final Path SAMPLE = REPO_ROOT.resolve("samples/gradle-boot3-service");
    static final Path EXPECTED = REPO_ROOT.resolve("samples/expected-gradle-output");
    static final String DISPLAY_TARGET = "samples/gradle-boot3-service";
    static final Instant FIXED_INSTANT = Instant.parse("2026-12-19T12:00:00Z");

    static ScanResult scan(ScanProfile profile) throws IOException {
        return new Scanner(RuleCatalog.all(), Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC)).scan(SAMPLE, DISPLAY_TARGET, profile);
    }

    static Map<String, List<Finding>> perRule(ScanResult result) {
        Map<String, List<Finding>> perRule = new LinkedHashMap<>();
        for (Finding finding : result.findings()) {
            perRule.computeIfAbsent(finding.rule().id(), k -> new java.util.ArrayList<>()).add(finding);
        }
        return perRule;
    }

    @Test
    void gradleFilesAreLoadedWithTheirKinds() throws IOException {
        ProjectScan project = ProjectLoader.load(SAMPLE);
        Map<String, FileKind> kinds = new LinkedHashMap<>();
        for (SourceFile file : project.files()) {
            if (!file.kind().equals(FileKind.JAVA)) {
                kinds.put(file.relativePath(), file.kind());
            }
        }
        assertEquals(FileKind.GRADLE_BUILD, kinds.get("build.gradle.kts"));
        assertEquals(FileKind.GRADLE_BUILD, kinds.get("settings.gradle.kts"));
        assertEquals(FileKind.GRADLE_BUILD, kinds.get("gradle/libs.versions.toml"));
        assertEquals(FileKind.GRADLE_BUILD, kinds.get("gradle/wrapper/gradle-wrapper.properties"));
        assertEquals(FileKind.YAML, kinds.get("src/main/resources/application.yml"));
        assertEquals(FileKind.DOCKERFILE, kinds.get("Dockerfile"));
        assertEquals(15, project.files().size(), "9 Java + 4 Gradle files + application.yml + Dockerfile");
    }

    @Test
    void gradleFixtureFiresTheBuildFileRulesOnBuildGradleKts() throws IOException {
        ScanResult result = scan(ScanProfile.ALL);
        Map<String, List<Finding>> perRule = perRule(result);
        // dependency rules written for pom.xml, now firing on build.gradle.kts with exact lines
        assertEquals(List.of(32), lines(perRule.get("SB4-001")), "implementation(\"org.springframework.boot:spring-boot-starter-web\")");
        assertEquals(List.of(33), lines(perRule.get("SB4-002")), "spring-boot-starter-json");
        assertEquals(List.of(39), lines(perRule.get("SB4-003")), "undertow starter inside an exclude block");
        assertEquals(List.of(37), lines(perRule.get("SB4-034")), "spring-boot-autoconfigure");
        assertEquals(List.of(43, 44, 45), lines(perRule.get("JDK-009")), "lombok and byte-buddy via the catalog, asm via version.ref");
        assertTrue(perRule.get("JDK-009").get(2).message().contains("org.ow2.asm:asm:7.1"), perRule.get("JDK-009").get(2).message());
        assertEquals(List.of(48), lines(perRule.get("JDK-003")), "javax.xml.bind:jaxb-api:2.2.11");
        assertEquals(List.of(49, 50), lines(perRule.get("JDK-012").subList(1, 3)), "javax.annotation-api and jsr305");
        assertEquals(3, perRule.get("JDK-012").size(), "plus the javax.annotation.PostConstruct import in Java");
        assertEquals(List.of(2, 8), lines(perRule.get("JDK-019")), "JDK 17 build and runtime images");
        assertTrue(perRule.get("JDK-019").stream().allMatch(f -> f.file().equals("Dockerfile")), "toolchain 17 is fine for Boot 3; the images are not");
        for (Finding finding : result.findings()) {
            assertFalse(finding.file().equals("gradle/libs.versions.toml"), "catalog entries are reported at their use site, not in the toml");
        }
        // the rest of the fixture
        assertEquals(2, perRule.get("JDK-007").size(), "SimpleDateFormat without an explicit locale");
        assertEquals(3, perRule.get("JDK-018").size());
        assertEquals(List.of(13), lines(perRule.get("JDK-013")), "hardcoded -Xmx512m");
        assertEquals(List.of(13), lines(perRule.get("JDK-017")), "UseZGC without ZGenerational");
        assertEquals(2, perRule.get("SB4-008").size());
        assertEquals(1, perRule.get("SB4-009").size());
        assertEquals(3, perRule.get("SB4-010").size());
        assertEquals(1, perRule.get("SB4-011").size());
        assertEquals(1, perRule.get("SB4-013").size());
        assertEquals(2, perRule.get("SB4-015").size());
        assertEquals(1, perRule.get("SB4-017").size());
        assertEquals(2, perRule.get("SB4-018").size());
        assertEquals(3, perRule.get("SB4-019").size());
        assertEquals(3, perRule.get("SB4-021").size());
        assertEquals(1, perRule.get("SB4-007").size());
        assertEquals(1, perRule.get("SB4-024").size());
        assertEquals(3, perRule.get("SB4-027").size());
        assertEquals(List.of(18), lines(perRule.get("SB4-028")), "maximum-pool-size=4 under virtual threads");
        assertEquals(1, perRule.get("SB4-030").size());
        assertEquals(List.of(27), lines(perRule.get("SB4-031")));
        assertEquals(1, perRule.get("SB4-026").size());
        assertEquals(1, perRule.get("SB4-012").size());
        // rules that must stay silent on this fixture
        assertFalse(perRule.containsKey("SB4-036"), "@Transactional methods in the fixture make no remote calls");
        assertFalse(perRule.containsKey("SB4-037"), "application.yml explicitly sets spring.jpa.open-in-view=false");
        assertFalse(perRule.containsKey("SB4-032"), "the Spring Boot Gradle plugin enables -parameters");
        assertFalse(perRule.containsKey("SB4-004"), "no hateoas starter");
        assertFalse(perRule.containsKey("SB4-005"), "json-path is declared for tests");
        assertFalse(perRule.containsKey("SB4-033"), "no Framework 7 removals");
        assertFalse(perRule.containsKey("SB4-016"), "no @SpyBean");
        assertFalse(perRule.containsKey("SB4-022"), "no ignoringAntMatchers");
        assertFalse(perRule.containsKey("JDK-001"), "no spring.factories");
        assertFalse(perRule.containsKey("JDK-002"), "no removed JVM flags");
        assertFalse(perRule.containsKey("JDK-016"), "no JDK internals");
        assertEquals(49, result.findings().size(), "total findings on the Gradle sample");
        assertEquals(20, result.counts().get(Severity.P0));
        assertEquals(24, result.counts().get(Severity.P1));
        assertEquals(5, result.counts().get(Severity.P2));
        assertEquals(57, result.ruleCount());
        for (int i = 1; i < result.findings().size(); i++) {
            Finding previous = result.findings().get(i - 1);
            Finding current = result.findings().get(i);
            assertTrue(previous.severity().rank() <= current.severity().rank());
            assertEquals(String.format("F-%05d", i + 1), current.id());
            assertFalse(current.file().startsWith("/"), "absolute path leaked: " + current.file());
        }
    }

    @Test
    void gradleFactsDriveTheProjectLevelRules() throws IOException {
        ScanResult result = scan(ScanProfile.ALL);
        assertEquals("3.2.12", result.facts().bootParentVersion(), "the Spring Boot plugin version replaces the Maven parent");
        assertEquals("17", result.facts().javaRelease(), "from the toolchain");
        assertTrue(result.facts().compilerParametersEnabled(), "the Spring Boot Gradle plugin configures -parameters");
        assertTrue(result.facts().usesGradle());
        assertTrue(result.facts().usesJdbc());
        assertTrue(result.facts().usesJackson());
        assertEquals(1, result.facts().moduleCount());
        assertEquals(9, result.facts().javaFileCount());
        assertTrue(result.facts().virtualThreadsEnabled());
        assertEquals(4, result.facts().hikariMaximumPoolSize());
        assertTrue(result.facts().hasDependency("org.ow2.asm", "asm"), "catalog alias resolved");
        assertTrue(result.facts().hasArtifact("jaxb-api"));
        assertFalse(result.facts().hasDependency("org.springframework.boot", "spring-boot-dependencies"), "BOM imports are not dependencies");
        assertEquals("build.gradle.kts", result.facts().gradle("build.gradle.kts").path());
        assertEquals(4, result.facts().buildFiles().size());
        assertEquals("src/main/resources/application.yml", result.facts().configFileForProjectFindings());
    }

    @Test
    void profilesPartitionTheFindings() throws IOException {
        ScanResult all = scan(ScanProfile.ALL);
        ScanResult jdk = scan(ScanProfile.JDK8_TO_25);
        ScanResult sb4 = scan(ScanProfile.SB4);
        assertEquals(16, jdk.findings().size(), "JDK-003 ×1, JDK-007 ×2, JDK-009 ×3, JDK-012 ×3, JDK-013, JDK-017, JDK-018 ×3, JDK-019 ×2");
        assertEquals(5, jdk.counts().get(Severity.P0));
        assertEquals(8, jdk.counts().get(Severity.P1));
        assertEquals(3, jdk.counts().get(Severity.P2));
        assertEquals(20, jdk.ruleCount());
        assertEquals(33, sb4.findings().size());
        assertEquals(15, sb4.counts().get(Severity.P0));
        assertEquals(16, sb4.counts().get(Severity.P1));
        assertEquals(2, sb4.counts().get(Severity.P2));
        assertEquals(37, sb4.ruleCount());
        assertEquals(jdk.findings().size() + sb4.findings().size(), all.findings().size());
        for (Finding finding : jdk.findings()) {
            assertTrue(finding.rule().id().startsWith("JDK-"), finding.rule().id());
        }
        for (Finding finding : sb4.findings()) {
            assertTrue(finding.rule().id().startsWith("SB4-"), finding.rule().id());
        }
    }

    @Test
    void goldenOutputsMatchTheCommittedFiles() throws IOException {
        ScanResult result = scan(ScanProfile.ALL);
        String committedJson = Files.readString(EXPECTED.resolve("findings.json"), StandardCharsets.UTF_8);
        assertEquals(stripVolatile(committedJson), stripVolatile(JsonRenderer.render(result)));
        assertTrue(committedJson.contains("\"toolVersion\": \"0.3.1\""));
        assertTrue(committedJson.contains("\"file\": \"build.gradle.kts\""));
        assertEquals(Files.readString(EXPECTED.resolve(ReportFormat.SARIF.fileName()), StandardCharsets.UTF_8).replaceAll("\"endTimeUtc\": \"[^\"]*\"", ""),
                SarifRenderer.render(result).replaceAll("\"endTimeUtc\": \"[^\"]*\"", ""));
        String md = MarkdownRenderer.executiveSummary(result);
        assertTrue(md.contains("(profile: all)"));
        assertTrue(md.contains("| **Total** | **49** |"), md);
        assertEquals(Files.readString(EXPECTED.resolve("executive-summary.md"), StandardCharsets.UTF_8)
                .replaceAll("Generated: [^·]*·", ""), md.replaceAll("Generated: [^·]*·", ""));
        assertTrue(Files.readString(EXPECTED.resolve("findings.md"), StandardCharsets.UTF_8).contains("· `build.gradle.kts:39`"));
        assertTrue(Files.readString(EXPECTED.resolve("report.html"), StandardCharsets.UTF_8).contains("build.gradle.kts"));
    }

    private static List<Integer> lines(List<Finding> findings) {
        return findings.stream().map(Finding::line).toList();
    }

    private static String stripVolatile(String json) {
        return json.replaceAll("\"generatedAt\": \"[^\"]*\"", "\"generatedAt\": \"<ignored>\"")
                .replaceAll("\"linesScanned\": \\d+", "\"linesScanned\": <ignored>");
    }
}
