package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.render.ReportFormat;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.quietstack.sb4.RepoRoot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleCatalogTest {

    @Test
    void catalogHasAtLeastTwentyUniqueRules() {
        assertTrue(RuleCatalog.size() >= 55, "only " + RuleCatalog.size() + " rules");
        Set<String> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (Rule rule : RuleCatalog.all()) {
            RuleInfo info = rule.info();
            assertTrue(ids.add(info.id()), "duplicate id " + info.id());
            assertTrue(names.add(info.name()), "duplicate name " + info.name());
            assertTrue(info.id().matches("(?:SB4|JDK)-\\d{3}"), info.id());
            assertTrue(info.name().matches("[a-z0-9-]+"), info.name());
            assertNotNull(info.title());
            assertNotNull(info.category());
            assertNotNull(info.defaultSeverity());
            assertTrue(info.unitHours() > 0, info.id() + " has zero effort");
            assertNotNull(info.remediation());
            assertTrue(info.reference().startsWith("https://"), info.id() + " reference");
            assertTrue(rule.targets().size() >= 1);
        }
    }

    @Test
    void everyCategoryHasAtLeastOneRuleAndEverySeverityIsUsed() {
        Set<io.quietstack.sb4.model.Category> categories = new HashSet<>();
        Set<Severity> severities = new HashSet<>();
        for (Rule rule : RuleCatalog.all()) {
            categories.add(rule.info().category());
            severities.add(rule.info().defaultSeverity());
        }
        assertEquals(Set.of(io.quietstack.sb4.model.Category.values()), categories);
        assertEquals(Set.of(Severity.values()), severities);
    }

    @Test
    void requiredBoot4TopicsAreCovered() {
        RuleInfo starters = RuleCatalog.byId("SB4-001").info();
        RuleInfo jackson = RuleCatalog.byId("SB4-008").info();
        RuleInfo mockBean = RuleCatalog.byId("SB4-015").info();
        RuleInfo security = RuleCatalog.byId("SB4-019").info();
        RuleInfo hikari = RuleCatalog.byId("SB4-028").info();
        RuleInfo hibernate = RuleCatalog.byId("SB4-025").info();
        RuleInfo javax = RuleCatalog.byId("SB4-024").info();
        RuleInfo properties = RuleCatalog.byId("SB4-027").info();
        assertEquals(io.quietstack.sb4.model.Category.STARTERS, starters.category());
        assertEquals(io.quietstack.sb4.model.Category.JACKSON, jackson.category());
        assertEquals(io.quietstack.sb4.model.Category.TESTING, mockBean.category());
        assertEquals(io.quietstack.sb4.model.Category.SECURITY, security.category());
        assertEquals(io.quietstack.sb4.model.Category.VIRTUAL_THREADS, hikari.category());
        assertEquals(io.quietstack.sb4.model.Category.PERSISTENCE, hibernate.category());
        assertEquals(io.quietstack.sb4.model.Category.JAKARTA, javax.category());
        assertEquals(io.quietstack.sb4.model.Category.PROPERTIES, properties.category());
        assertNull(RuleCatalog.byId("SB4-999"));
    }

    @Test
    void recipeNamesPointAtShippedRecipes() {
        Set<String> expected = Set.of("io.quietstack.sb4recipes.sb4-starters", "io.quietstack.sb4recipes.sb4-jackson-3",
                "io.quietstack.sb4recipes.sb4-mockito-bean", "io.quietstack.sb4recipes.sb4-properties",
                "io.quietstack.sb4recipes.sb4-security-7", "io.quietstack.sb4recipes.sb4-hibernate-7");
        for (Rule rule : RuleCatalog.all()) {
            String recipe = rule.info().recipe();
            if (recipe != null && recipe.startsWith("io.quietstack")) {
                assertTrue(expected.contains(recipe), recipe);
            }
        }
    }

    @Test
    void jdkRulesAreCompleteAndConsistentlyCategorised() {
        assertEquals(57, RuleCatalog.size(), "37 Spring Boot 4 rules + 20 JDK rules");
        String[][] expected = {
                {"JDK-001", "P0"}, {"JDK-002", "P0"}, {"JDK-003", "P0"}, {"JDK-004", "P0"}, {"JDK-005", "P0"},
                {"JDK-006", "P1"}, {"JDK-007", "P1"}, {"JDK-008", "P1"}, {"JDK-009", "P0"}, {"JDK-010", "P1"},
                {"JDK-011", "P1"}, {"JDK-012", "P0"}, {"JDK-013", "P1"}, {"JDK-014", "P1"}, {"JDK-015", "P1"},
                {"JDK-016", "P1"}, {"JDK-017", "P1"}, {"JDK-018", "P2"}, {"JDK-019", "P1"}, {"JDK-020", "P1"}};
        for (String[] spec : expected) {
            Rule rule = RuleCatalog.byId(spec[0]);
            assertNotNull(rule, spec[0]);
            assertEquals(Severity.fromString(spec[1]), rule.info().defaultSeverity(), spec[0] + " default severity");
            assertEquals(io.quietstack.sb4.model.Category.JDK, rule.info().category(), spec[0] + " category");
            assertEquals(1, io.quietstack.sb4.model.Category.JDK.wave(), "JDK baseline belongs to the Boot 3.5 pre-flight wave");
            assertTrue(rule.info().title().length() < 240, spec[0] + " title is too long for the table");
            assertTrue(rule.info().reference().contains("openjdk.org/jeps/") || rule.info().reference().contains("docs.oracle.com")
                    || rule.info().reference().contains("spring.io") || rule.info().reference().contains("github.com/spring-projects"),
                    spec[0] + " reference should be a JEP, JDK doc or Spring guide: " + rule.info().reference());
        }
        assertNull(RuleCatalog.byId("JDK-021"));
        assertEquals(37, RuleCatalog.all(io.quietstack.sb4.model.ScanProfile.SB4).size());
        assertEquals(20, RuleCatalog.all(io.quietstack.sb4.model.ScanProfile.JDK8_TO_25).size());
        assertEquals(57, RuleCatalog.all(io.quietstack.sb4.model.ScanProfile.ALL).size());
        for (Rule rule : RuleCatalog.all(io.quietstack.sb4.model.ScanProfile.JDK8_TO_25)) {
            assertTrue(rule.id().startsWith("JDK-"), rule.id());
        }
        for (Rule rule : RuleCatalog.all(io.quietstack.sb4.model.ScanProfile.SB4)) {
            assertTrue(rule.id().startsWith("SB4-"), rule.id());
        }
    }

    @Test
    void launchFileKindsAreRecognised() {
        assertEquals(io.quietstack.sb4.source.FileKind.SPRING_FACTORIES, io.quietstack.sb4.source.SourceFile.kindOf("service/src/main/resources/META-INF/spring.factories"));
        assertEquals(io.quietstack.sb4.source.FileKind.DOCKERFILE, io.quietstack.sb4.source.SourceFile.kindOf("Dockerfile"));
        assertEquals(io.quietstack.sb4.source.FileKind.DOCKERFILE, io.quietstack.sb4.source.SourceFile.kindOf("deploy/Dockerfile.prod"));
        assertEquals(io.quietstack.sb4.source.FileKind.DOCKERFILE, io.quietstack.sb4.source.SourceFile.kindOf("docker/app.dockerfile"));
        assertEquals(io.quietstack.sb4.source.FileKind.SCRIPT, io.quietstack.sb4.source.SourceFile.kindOf("start.sh"));
        assertEquals(io.quietstack.sb4.source.FileKind.SCRIPT, io.quietstack.sb4.source.SourceFile.kindOf("src/main/jvm.options"));
        assertEquals(io.quietstack.sb4.source.FileKind.SCRIPT, io.quietstack.sb4.source.SourceFile.kindOf("Procfile"));
        assertEquals(io.quietstack.sb4.source.FileKind.OTHER, io.quietstack.sb4.source.SourceFile.kindOf("Dockerfile.md"));
        assertEquals(io.quietstack.sb4.source.FileKind.OTHER, io.quietstack.sb4.source.SourceFile.kindOf("src/main/resources/META-INF/spring.factories.bak"));
        assertEquals(io.quietstack.sb4.source.FileKind.YAML, io.quietstack.sb4.source.SourceFile.kindOf("deploy/k8s/deployment.yaml"));
        // Gradle build files
        for (String gradle : List.of("build.gradle", "build.gradle.kts", "settings.gradle", "settings.gradle.kts", "gradle/libs.versions.toml",
                "gradle/wrapper/gradle-wrapper.properties", "service/build.gradle.kts", "service/gradle/libs.versions.toml")) {
            assertEquals(io.quietstack.sb4.source.FileKind.GRADLE_BUILD, io.quietstack.sb4.source.SourceFile.kindOf(gradle), gradle);
        }
        assertEquals(io.quietstack.sb4.source.FileKind.PROPERTIES, io.quietstack.sb4.source.SourceFile.kindOf("gradle.properties"), "read as a properties file, not a build script");
        assertEquals(io.quietstack.sb4.source.FileKind.OTHER, io.quietstack.sb4.source.SourceFile.kindOf("build.gradle.bak"));
        assertEquals(io.quietstack.sb4.source.FileKind.OTHER, io.quietstack.sb4.source.SourceFile.kindOf("libs.versions.toml"), "only under gradle/");
        // JDK rules cover every new launch-file kind
        Set<io.quietstack.sb4.source.FileKind> covered = new HashSet<>();
        for (Rule rule : RuleCatalog.all()) {
            covered.addAll(rule.targets());
        }
        for (io.quietstack.sb4.source.FileKind kind : io.quietstack.sb4.source.FileKind.values()) {
            if (kind != io.quietstack.sb4.source.FileKind.OTHER) {
                assertTrue(covered.contains(kind), "no rule targets " + kind);
            }
        }
    }

    @Test
    void scanProfilesParseIdsAndRejectUnknownOnes() throws IOException {
        for (io.quietstack.sb4.model.ScanProfile profile : io.quietstack.sb4.model.ScanProfile.values()) {
            assertEquals(profile, io.quietstack.sb4.model.ScanProfile.fromId(" " + profile.id().toUpperCase(java.util.Locale.ROOT) + " "));
        }
        assertEquals(List.of("all", "sb4", "jdk8-to-25"), io.quietstack.sb4.model.ScanProfile.ids());
        try {
            io.quietstack.sb4.model.ScanProfile.fromId("jdk");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("Unknown profile 'jdk'"), expected.getMessage());
        }
    }

    @Test
    void rulesJsonAndMarkdownListEveryRule() {
        String json = ReportFormat.rulesJson();
        String md = RuleCatalog.markdownTable();
        for (Rule rule : RuleCatalog.all()) {
            assertTrue(json.contains("\"" + rule.id() + "\""), rule.id());
            assertTrue(md.contains("| " + rule.id() + " | "), rule.id());
        }
        assertTrue(json.contains("\"ruleCount\": " + RuleCatalog.size()));
    }

    @Test
    void readmeRuleCatalogMatchesCode() throws IOException {
        Path readme = RepoRoot.locate().resolve("README.md");
        assertTrue(Files.exists(readme), "README.md missing");
        String content = Files.readString(readme, StandardCharsets.UTF_8);
        List<String> expected = List.of(RuleCatalog.markdownTable().split("\n"));
        int matched = 0;
        List<String> lines = List.of(content.split("\n"));
        for (String expectedLine : expected) {
            if (expectedLine.isBlank()) {
                continue;
            }
            assertTrue(lines.contains(expectedLine), "README rule table drifted from RuleCatalog: " + expectedLine);
            matched++;
        }
        assertEquals(RuleCatalog.size() + 2, matched);
    }
}
