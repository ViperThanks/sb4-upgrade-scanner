package io.quietstack.sb4.inventory;

import org.junit.jupiter.api.Test;

import java.util.List;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.source.SourceFile;

import static io.quietstack.sb4.rules.RuleTestKit.POM;
import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.facts;
import static io.quietstack.sb4.rules.RuleTestKit.file;
import static io.quietstack.sb4.rules.RuleTestKit.pomWith;
import static io.quietstack.sb4.rules.RuleTestKit.scan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Repository-level facts that depend on more than one file: where project-level property findings are anchored. */
class InventoryBuilderTest {

    static final String WORKFLOW = ".github/workflows/ci.yml";
    static final String DEPLOYMENT = "deploy/k8s/deployment.yaml";
    static final String COMPOSE = "docker-compose.yml";
    static final String APPLICATION_YML = "src/main/resources/application.yml";

    static final SourceFile[] NON_SPRING_YAML = {
            file(WORKFLOW, "name: CI\non: [push]\njobs:\n  build:\n    runs-on: ubuntu-latest\n"),
            file(DEPLOYMENT, "apiVersion: apps/v1\nkind: Deployment\n"),
            file(COMPOSE, "services:\n  db:\n    image: postgres:16\n")};

    static SourceFile[] concat(SourceFile[] a, SourceFile... b) {
        SourceFile[] out = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    @Test
    void projectLevelPropertyFindingsAnchorOnASpringConfigFileNeverOnOtherYaml() {
        SourceFile application = file(APPLICATION_YML, "spring:\n  application:\n    name: demo\n");
        SourceFile pom = file(POM, pomWith("com.fasterxml.jackson.core:jackson-databind", "spring-boot-starter-web"));
        ProjectFacts facts = facts(concat(NON_SPRING_YAML, pom, application));
        assertTrue(facts.usesJackson());
        assertEquals(APPLICATION_YML, facts.configFileForProjectFindings(),
                "workflow, manifest and compose files sort before src/ but are not Spring configuration");

        SourceFile[] others = {pom, application, file(DEPLOYMENT, "apiVersion: apps/v1\n"), file(COMPOSE, "services: {}\n")};
        List<Finding> anchored = scan("SB4-012", application, others);
        assertEquals(1, anchored.size());
        assertEquals(1, anchored.get(0).line());
        SourceFile workflow = file(WORKFLOW, "name: CI\non: [push]\n");
        assertNone(scan("SB4-012", workflow, others), "the workflow file is not a Spring config file");
        assertNone(scan("SB4-012", file(COMPOSE, "services: {}\n"), others));
        assertNone(scan("SB4-012", file(DEPLOYMENT, "apiVersion: apps/v1\n"), pom, application, workflow));
        assertNone(scan("SB4-012", file(POM, pomWith("com.fasterxml.jackson.core:jackson-databind")),
                file(APPLICATION_YML, "spring:\n  jackson:\n    mapper:\n      sort-properties-alphabetically: false\n")), "the pin silences SB4-012");
    }

    @Test
    void springConfigFilesAreRecognisedByNameAndChosenInPathOrder() {
        for (String spring : List.of("src/main/resources/application.yml", "config/application-prod.properties", "src/test/resources/application-test.properties",
                "module/src/main/resources/application.yaml", "config/bootstrap.yml", "src/main/resources/bootstrap-legacy.yaml", "deploy/application-template.yml")) {
            assertTrue(InventoryBuilder.isSpringConfigFile(spring), spring);
        }
        for (String notSpring : List.of(WORKFLOW, DEPLOYMENT, COMPOSE, "config/settings.yml", "src/main/resources/logback.xml",
                "src/main/resources/applications.yml", "src/main/resources/my-application.yml", "src/main/resources/application.xml")) {
            assertFalse(InventoryBuilder.isSpringConfigFile(notSpring), notSpring);
        }
        SourceFile pom = file(POM, pomWith("spring-boot-starter-web"));
        SourceFile prod = file("src/main/resources/application-prod.properties", "spring.mvc.locale=de\n");
        SourceFile application = file(APPLICATION_YML, "spring:\n  application:\n    name: demo\n");
        assertEquals("src/main/resources/application-prod.properties", facts(concat(NON_SPRING_YAML, prod, application, pom)).configFileForProjectFindings(),
                "the first Spring config file in path order wins (unchanged anchor for the golden fixtures)");
        assertEquals(APPLICATION_YML, facts(concat(NON_SPRING_YAML, pom, file("config/settings.yml", "a: b\n"), application)).configFileForProjectFindings(),
                "a settings file that sorts before src/ does not steal the anchor");
    }

    @Test
    void withoutAnySpringConfigFileTheFirstConfigFileIsTheAnchor() {
        SourceFile pom = file(POM, pomWith("com.fasterxml.jackson.core:jackson-databind"));
        assertEquals(WORKFLOW, facts(concat(NON_SPRING_YAML, pom, file("config/settings.yml", "a: b\n"))).configFileForProjectFindings(),
                "unchanged fallback: the first config file in path order");
        assertEquals(POM, facts(pom).configFileForProjectFindings(), "no config file at all: the POM carries project-level findings");
        assertEquals("build.gradle.kts", facts(file("build.gradle.kts", "plugins { java }\n")).configFileForProjectFindings());
    }
}
