package io.quietstack.sb4.rules;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import io.quietstack.sb4.inventory.InventoryBuilder;
import io.quietstack.sb4.inventory.ProjectFacts;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.source.ProjectScan;
import io.quietstack.sb4.source.SourceFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Helpers for rule tests: build a {@link Rule.ScanContext} from source strings and assert on findings. */
public final class RuleTestKit {
    public static final Path ROOT = Paths.get("").toAbsolutePath().normalize();
    public static final String MAIN_JAVA = "src/main/java/demo/Sample.java";
    public static final String TEST_JAVA = "src/test/java/demo/SampleTest.java";
    public static final String YAML = "src/main/resources/application.yml";
    public static final String PROPERTIES = "src/main/resources/application.properties";
    public static final String POM = "pom.xml";
    public static final String GRADLE_KTS = "build.gradle.kts";
    public static final String GRADLE = "build.gradle";
    public static final String SETTINGS_KTS = "settings.gradle.kts";
    public static final String CATALOG = "gradle/libs.versions.toml";
    public static final String WRAPPER = "gradle/wrapper/gradle-wrapper.properties";
    public static final String DOCKERFILE = "Dockerfile";
    public static final String SCRIPT = "start.sh";
    public static final String PROCFILE = "Procfile";
    public static final String K8S_YAML = "deploy/deployment.yaml";
    public static final String SPRING_FACTORIES = "src/main/resources/META-INF/spring.factories";

    private RuleTestKit() {
    }

    public static Rule rule(String ruleId) {
        Rule rule = RuleCatalog.byId(ruleId);
        assertNotNull(rule, "unknown rule " + ruleId);
        return rule;
    }

    public static SourceFile file(String relativePath, String text) {
        return SourceFile.of(ROOT, relativePath, text);
    }

    public static ProjectScan project(SourceFile... files) {
        return new ProjectScan(ROOT, List.of(files));
    }

    public static ProjectFacts facts(SourceFile... files) {
        return InventoryBuilder.build(project(files));
    }

    public static Rule.ScanContext context(SourceFile target, SourceFile... others) {
        List<SourceFile> all = new ArrayList<>();
        all.add(target);
        all.addAll(List.of(others));
        ProjectScan scan = project(all.toArray(new SourceFile[0]));
        return new Rule.ScanContext(scan, InventoryBuilder.build(scan), target);
    }

    public static List<Finding> scan(String ruleId, SourceFile target, SourceFile... others) {
        Rule rule = rule(ruleId);
        assertTrue(rule.targets().contains(target.kind()), ruleId + " does not target " + target.kind());
        return rule.scan(context(target, others));
    }

    public static List<Finding> java(String ruleId, String source) {
        return scan(ruleId, file(MAIN_JAVA, source));
    }

    public static List<Finding> test(String ruleId, String source) {
        return scan(ruleId, file(TEST_JAVA, source));
    }

    public static List<Finding> yaml(String ruleId, String yaml) {
        return scan(ruleId, file(YAML, yaml));
    }

    public static List<Finding> properties(String ruleId, String properties) {
        return scan(ruleId, file(PROPERTIES, properties));
    }

    public static List<Finding> pom(String ruleId, String pom) {
        return scan(ruleId, file(POM, pom));
    }

    public static List<Finding> gradle(String ruleId, String path, String text) {
        return scan(ruleId, file(path, text));
    }

    /** Minimal Gradle version catalog with the given {@code [libraries]} lines (raw TOML bodies). */
    public static SourceFile catalog(String... libraries) {
        StringBuilder sb = new StringBuilder("[versions]\nboot = \"3.2.12\"\n\n[libraries]\n");
        for (String library : libraries) {
            sb.append(library).append('\n');
        }
        sb.append("\n[plugins]\nspring-boot = { id = \"org.springframework.boot\", version.ref = \"boot\" }\n");
        return file(CATALOG, sb.toString());
    }

    public static List<Finding> dockerfile(String ruleId, String text) {
        return scan(ruleId, file(DOCKERFILE, text));
    }

    public static List<Finding> script(String ruleId, String text) {
        return scan(ruleId, file(SCRIPT, text));
    }

    /** Minimal Boot 2.7 POM with the given (groupId:artifactId:version) dependencies and plugin pins. */
    public static String legacyPom(String parentVersion, String javaVersion, String... dependencies) {
        StringBuilder sb = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>demo</groupId>
                  <artifactId>demo-legacy</artifactId>
                  <version>1.0.0</version>
                """);
        if (parentVersion != null) {
            sb.append("  <parent><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-parent</artifactId><version>")
                    .append(parentVersion).append("</version></parent>\n");
        }
        sb.append("  <properties><java.version>").append(javaVersion).append("</java.version></properties>\n");
        if (dependencies.length > 0) {
            sb.append("  <dependencies>\n");
            for (String coordinates : dependencies) {
                String[] parts = coordinates.split(":");
                sb.append("    <dependency><groupId>").append(parts[0]).append("</groupId><artifactId>").append(parts[1]).append("</artifactId>");
                if (parts.length > 2) {
                    sb.append("<version>").append(parts[2]).append("</version>");
                }
                sb.append("</dependency>\n");
            }
            sb.append("  </dependencies>\n");
        }
        sb.append("</project>\n");
        return sb.toString();
    }

    public static String compilerPlugin(String version, String configuration) {
        return """
                <plugin>
                  <groupId>org.apache.maven.plugins</groupId>
                  <artifactId>maven-compiler-plugin</artifactId>
                  <version>%s</version>
                  <configuration>%s</configuration>
                </plugin>
                """.formatted(version, configuration);
    }

    public static String surefirePlugin(String version) {
        return """
                <plugin>
                  <groupId>org.apache.maven.plugins</groupId>
                  <artifactId>maven-surefire-plugin</artifactId>
                  <version>%s</version>
                </plugin>
                """.formatted(version);
    }

    public static void assertOnly(List<Finding> findings, String ruleId, int expectedCount) {
        assertEquals(expectedCount, findings.size(), "findings for " + ruleId + ": " + describe(findings));
        for (Finding finding : findings) {
            assertEquals(ruleId, finding.rule().id());
            assertEquals("", finding.id(), "ids are assigned by the Scanner, not by rules");
        }
    }

    public static void assertNone(List<Finding> findings) {
        assertTrue(findings.isEmpty(), "expected no findings but got: " + describe(findings));
    }

    public static void assertNone(List<Finding> findings, String message) {
        assertTrue(findings.isEmpty(), message + " — expected no findings but got: " + describe(findings));
    }

    public static List<Integer> lines(List<Finding> findings) {
        List<Integer> lines = new ArrayList<>();
        for (Finding finding : findings) {
            lines.add(finding.line());
        }
        return lines;
    }

    public static String describe(List<Finding> findings) {
        StringBuilder sb = new StringBuilder("[");
        for (Finding finding : findings) {
            sb.append(finding.rule().id()).append('@').append(finding.line()).append(": ").append(finding.message()).append("; ");
        }
        return sb.append(']').toString();
    }

    /** Minimal Boot 3 POM snippet with the given dependency artifactIds (org.springframework.boot group). */
    public static String pomWith(String... artifactIds) {
        StringBuilder sb = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>demo</groupId>
                  <artifactId>demo-app</artifactId>
                  <version>1.0.0</version>
                  <dependencies>
                """);
        for (String artifactId : artifactIds) {
            String groupId = artifactId.contains(":") ? artifactId.substring(0, artifactId.indexOf(':')) : "org.springframework.boot";
            String artifact = artifactId.contains(":") ? artifactId.substring(artifactId.indexOf(':') + 1) : artifactId;
            sb.append("    <dependency><groupId>").append(groupId).append("</groupId><artifactId>").append(artifact)
                    .append("</artifactId></dependency>\n");
        }
        sb.append("  </dependencies>\n</project>\n");
        return sb.toString();
    }

    public static final String VT_ON = """
            spring:
              threads:
                virtual:
                  enabled: true
            """;

    public static final String VT_OFF = """
            spring:
              threads:
                virtual:
                  enabled: false
            """;
}
