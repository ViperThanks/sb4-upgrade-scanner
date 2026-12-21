package io.quietstack.sb4;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.ScanProfile;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.render.JsonRenderer;
import io.quietstack.sb4.render.MarkdownRenderer;
import io.quietstack.sb4.rules.RuleCatalog;
import io.quietstack.sb4.source.FileKind;
import io.quietstack.sb4.source.ProjectLoader;
import io.quietstack.sb4.source.ProjectScan;
import io.quietstack.sb4.source.SourceFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests against the second golden fixture {@code samples/jdk8-legacy-service} (a JDK 8 + Boot 2.7
 * service) and its committed {@code samples/expected-jdk8-output/}. Every JDK rule fires at least once, the
 * three scan profiles partition the findings exactly, and the JSON output matches the committed file byte for
 * byte (ignoring the timestamp).
 */
class Jdk8GoldenSampleTest {
    static final Path REPO_ROOT = RepoRoot.locate();
    static final Path SAMPLE = REPO_ROOT.resolve("samples/jdk8-legacy-service");
    static final Path EXPECTED = REPO_ROOT.resolve("samples/expected-jdk8-output");
    static final String DISPLAY_TARGET = "samples/jdk8-legacy-service";
    static final Instant FIXED_INSTANT = Instant.parse("2026-12-19T12:00:00Z");

    static ScanResult scan(ScanProfile profile) throws IOException {
        return new Scanner(RuleCatalog.all(), Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC)).scan(SAMPLE, DISPLAY_TARGET, profile);
    }

    static Map<String, Integer> perRule(ScanResult result) {
        Map<String, Integer> perRule = new LinkedHashMap<>();
        for (Finding finding : result.findings()) {
            perRule.merge(finding.rule().id(), 1, Integer::sum);
        }
        return perRule;
    }

    @Test
    void legacyFixtureFiresEveryJdkRuleOnceOrMore() throws IOException {
        ScanResult result = scan(ScanProfile.ALL);
        Map<String, Integer> perRule = perRule(result);
        // one assertion per JDK rule: the count is pinned so a detector change shows up in review
        assertEquals(1, perRule.get("JDK-001"), "EnableAutoConfiguration key in spring.factories");
        assertEquals(17, perRule.get("JDK-002"), "removed JVM flags in start.sh, Dockerfile, Procfile and the manifest");
        assertEquals(7, perRule.get("JDK-003"), "JAXB/BASE64Encoder imports + jaxb-api 2.2.11 + soap-api in the POM");
        assertEquals(7, perRule.get("JDK-004"), "AccessController/PrivilegedAction imports, SecurityManager, doPrivileged, stop/suspend/resume");
        assertEquals(5, perRule.get("JDK-005"), "sun.misc.Unsafe import, theUnsafe idiom, objectFieldOffset");
        assertEquals(3, perRule.get("JDK-006"), "setAccessible(true) without --add-opens");
        assertEquals(4, perRule.get("JDK-007"), "SimpleDateFormat default locale x2, Locale.CHINA, DateFormat.getDateTimeInstance()");
        assertEquals(6, perRule.get("JDK-008"), "new String(bytes), getBytes(), FileReader, FileWriter, InputStreamReader, defaultCharset()");
        assertEquals(7, perRule.get("JDK-009"), "lombok, fastjson, kryo, cglib, asm, javassist, groovy");
        assertEquals(1, perRule.get("JDK-010"), "finalize() override");
        assertEquals(3, perRule.get("JDK-011"), "new Integer/Long in main and test code");
        assertEquals(5, perRule.get("JDK-012"), "javax.annotation imports + javax.annotation-api + jsr305 in the POM");
        assertEquals(6, perRule.get("JDK-013"), "removed cgroup flag + hardcoded -Xmx in five launch files");
        assertEquals(1, perRule.get("JDK-014"), "new URL(String)");
        assertEquals(3, perRule.get("JDK-015"), "jdk.nashorn import + nashorn/javascript engine lookups");
        assertEquals(8, perRule.get("JDK-016"), "javax.xml.soap imports x5, DirectBuffer, sun.reflect.Reflection");
        assertEquals(2, perRule.get("JDK-017"), "-XX:-ZGenerational, -XX:+UseZGC without the pin");
        assertEquals(8, perRule.get("JDK-018"), "static and singleton SimpleDateFormat fields, java.util.Date");
        assertEquals(6, perRule.get("JDK-019"), "java.version 1.8, compiler/surefire 2.x/3.8, source/target 1.8, openjdk:8 base image");
        assertEquals(3, perRule.get("JDK-020"), "Runtime.exec(String), System.exit, System.runFinalization");
        // the Boot 4 rules still see the Boot 2.7 service
        assertEquals(1, perRule.get("SB4-001"), "spring-boot-starter-web");
        assertEquals(2, perRule.get("SB4-015"), "@MockBean + SpringBootTest import");
        assertEquals(7, perRule.get("SB4-024"), "javax.xml.bind/soap/annotation remnants");
        assertEquals(2, perRule.get("SB4-026"), "deprecated JPA properties");
        assertEquals(1, perRule.get("SB4-027"), "server.max-http-header-size");
        assertEquals(1, perRule.get("SB4-030"), "static SimpleDateFormat under the virtual-thread lens");
        assertEquals(1, perRule.get("SB4-037"), "data-jpa without spring.jpa.open-in-view=false");
        assertFalse(perRule.containsKey("SB4-036"), "no transactional remote call in the legacy fixture");
        assertEquals(118, result.findings().size(), "total findings on the legacy sample");
        assertEquals(47, result.counts().get(Severity.P0));
        assertEquals(59, result.counts().get(Severity.P1));
        assertEquals(12, result.counts().get(Severity.P2));
        assertEquals(57, result.ruleCount());
        assertEquals("2.7.18", result.facts().bootParentVersion());
        assertEquals("1.8", result.facts().javaRelease());
        assertEquals(16, result.facts().javaFileCount());
        assertFalse(result.facts().virtualThreadsEnabled());
        for (int i = 1; i < result.findings().size(); i++) {
            Finding previous = result.findings().get(i - 1);
            Finding current = result.findings().get(i);
            assertTrue(previous.severity().rank() <= current.severity().rank());
            assertEquals(String.format("F-%05d", i + 1), current.id());
            assertFalse(current.file().startsWith("/"), "absolute path leaked: " + current.file());
        }
    }

    @Test
    void profilesPartitionTheFindings() throws IOException {
        ScanResult all = scan(ScanProfile.ALL);
        ScanResult jdk = scan(ScanProfile.JDK8_TO_25);
        ScanResult sb4 = scan(ScanProfile.SB4);
        assertEquals(103, jdk.findings().size());
        assertEquals(45, jdk.counts().get(Severity.P0));
        assertEquals(50, jdk.counts().get(Severity.P1));
        assertEquals(8, jdk.counts().get(Severity.P2));
        assertEquals(20, jdk.ruleCount());
        assertEquals(15, sb4.findings().size());
        assertEquals(2, sb4.counts().get(Severity.P0));
        assertEquals(9, sb4.counts().get(Severity.P1));
        assertEquals(4, sb4.counts().get(Severity.P2));
        assertEquals(37, sb4.ruleCount());
        assertEquals(jdk.findings().size() + sb4.findings().size(), all.findings().size());
        for (Finding finding : jdk.findings()) {
            assertTrue(finding.rule().id().startsWith("JDK-"), finding.rule().id());
            assertEquals(io.quietstack.sb4.model.Category.JDK, finding.rule().category());
        }
        for (Finding finding : sb4.findings()) {
            assertTrue(finding.rule().id().startsWith("SB4-"), finding.rule().id());
        }
        // every JDK rule is part of the focused profile and the catalog is partitioned exactly
        assertEquals(20, RuleCatalog.all(ScanProfile.JDK8_TO_25).size());
        assertEquals(37, RuleCatalog.all(ScanProfile.SB4).size());
    }

    @Test
    void launchFilesAndSpringFactoriesAreLoadedWithTheirKinds() throws IOException {
        ProjectScan project = ProjectLoader.load(SAMPLE);
        Map<String, FileKind> kinds = new LinkedHashMap<>();
        for (SourceFile file : project.files()) {
            if (!file.kind().equals(FileKind.JAVA)) {
                kinds.put(file.relativePath(), file.kind());
            }
        }
        assertEquals(FileKind.DOCKERFILE, kinds.get("Dockerfile"));
        assertEquals(FileKind.DOCKERFILE, kinds.get("Dockerfile.jdk21"));
        assertEquals(FileKind.SCRIPT, kinds.get("Procfile"));
        assertEquals(FileKind.SCRIPT, kinds.get("start.sh"));
        assertEquals(FileKind.SPRING_FACTORIES, kinds.get("src/main/resources/META-INF/spring.factories"));
        assertEquals(FileKind.YAML, kinds.get("deploy/k8s/deployment.yaml"));
        assertEquals(FileKind.YAML, kinds.get("src/main/resources/application.yml"));
        assertEquals(FileKind.POM, kinds.get("pom.xml"));
        assertEquals(24, project.files().size(), "16 Java + pom + application.yml + spring.factories + 2 Dockerfiles + start.sh + Procfile + deployment.yaml");
    }

    @Test
    void goldenJsonMatchesCommittedExpectedOutput() throws IOException {
        Path expectedJson = EXPECTED.resolve("findings.json");
        assertTrue(Files.exists(expectedJson), "golden findings.json missing; regenerate with the CLI jar");
        String fresh = JsonRenderer.render(scan(ScanProfile.ALL));
        String committed = Files.readString(expectedJson, StandardCharsets.UTF_8);
        assertEquals(stripVolatile(committed), stripVolatile(fresh));
        assertTrue(committed.contains("\"profile\": \"all\""));
        assertTrue(committed.contains("\"toolVersion\": \"0.3.1\""));
        assertTrue(committed.contains("\"ruleId\": \"JDK-001\""));
        String md = MarkdownRenderer.executiveSummary(scan(ScanProfile.ALL));
        assertTrue(md.contains("(profile: all)"));
        assertTrue(md.contains("| W1 Boot 3.5 latest + JDK 21 baseline |"));
        assertTrue(md.contains("| JDK 8 → 21/25 runtime |"));
    }

    private static String stripVolatile(String json) {
        return json.replaceAll("\"generatedAt\": \"[^\"]*\"", "\"generatedAt\": \"<ignored>\"")
                .replaceAll("\"target\": \"[^\"]*\"", "\"target\": \"<ignored>\"")
                .replaceAll("\"linesScanned\": \\d+", "\"linesScanned\": <ignored>");
    }
}
