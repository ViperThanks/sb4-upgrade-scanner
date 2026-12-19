package io.quietstack.sb4.rules;

import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static io.quietstack.sb4.rules.RuleTestKit.pom;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every starter rule: one positive and one negative fixture. */
class StarterRulesTest {

    // ---------- SB4-001 spring-boot-starter-web -> webmvc ----------
    @Test
    void starterWeb_isFlagged() {
        assertOnly(pom("SB4-001", RuleTestKit.pomWith("spring-boot-starter-web", "spring-boot-starter-data-jpa")), "SB4-001", 1);
    }

    @Test
    void starterWebMvc_isNotFlagged() {
        assertNone(pom("SB4-001", RuleTestKit.pomWith("spring-boot-starter-webmvc", "spring-boot-starter-data-jpa")));
    }

    // ---------- SB4-002 spring-boot-starter-json -> jackson ----------
    @Test
    void starterJson_isFlagged() {
        List<io.quietstack.sb4.model.Finding> findings = pom("SB4-002", RuleTestKit.pomWith("spring-boot-starter-json"));
        assertOnly(findings, "SB4-002", 1);
        assertEquals(io.quietstack.sb4.model.Severity.P1, findings.get(0).severity());
    }

    @Test
    void starterJackson_isNotFlagged() {
        assertNone(pom("SB4-002", RuleTestKit.pomWith("spring-boot-starter-jackson")));
    }

    // ---------- SB4-003 undertow removed ----------
    @Test
    void undertow_isP0() {
        List<io.quietstack.sb4.model.Finding> findings = pom("SB4-003", RuleTestKit.pomWith("spring-boot-starter-undertow"));
        assertOnly(findings, "SB4-003", 1);
        assertEquals(io.quietstack.sb4.model.Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("does not exist in Boot 4"));
    }

    @Test
    void tomcat_isNotFlagged() {
        assertNone(pom("SB4-003", RuleTestKit.pomWith("spring-boot-starter-tomcat")));
    }

    // ---------- SB4-004 hateoas removed ----------
    @Test
    void hateoas_isP0() {
        List<io.quietstack.sb4.model.Finding> findings = pom("SB4-004", RuleTestKit.pomWith("spring-boot-starter-hateoas"));
        assertOnly(findings, "SB4-004", 1);
        assertEquals(io.quietstack.sb4.model.Severity.P0, findings.get(0).severity());
    }

    @Test
    void directHateoasLibrary_isNotFlagged() {
        assertNone(pom("SB4-004", RuleTestKit.pomWith("org.springframework.hateoas:spring-hateoas")));
    }

    // ---------- SB4-034 direct spring-boot-autoconfigure ----------
    @Test
    void directAutoconfigure_isFlagged() {
        assertOnly(pom("SB4-034", RuleTestKit.pomWith("spring-boot-autoconfigure")), "SB4-034", 1);
    }

    @Test
    void starterWithoutDirectAutoconfigure_isNotFlagged() {
        assertNone(pom("SB4-034", RuleTestKit.pomWith("spring-boot-starter-web", "spring-boot-starter-actuator")));
    }

    // ---------- SB4-006 actuator package split ----------
    @Test
    void actuatorHealthImport_isFlaggedWithNewPackage() {
        String source = """
                package demo;
                import org.springframework.boot.actuate.health.Health;
                import org.springframework.boot.actuate.health.HealthIndicator;
                import org.springframework.stereotype.Component;
                @Component
                public class Sample implements HealthIndicator {
                    public Health health() { return Health.up().build(); }
                }
                """;
        List<io.quietstack.sb4.model.Finding> findings = RuleTestKit.java("SB4-006", source);
        assertOnly(findings, "SB4-006", 2);
        assertEquals(List.of(2, 3), lines(findings));
        assertTrue(findings.get(0).message().contains("org.springframework.boot.health.contributor."));
    }

    @Test
    void boot4HealthImport_isNotFlagged() {
        String source = """
                package demo;
                import org.springframework.boot.health.contributor.Health;
                import org.springframework.boot.health.contributor.HealthIndicator;
                public class Sample implements HealthIndicator {
                    public Health health() { return Health.up().build(); }
                }
                """;
        assertNone(RuleTestKit.java("SB4-006", source));
    }

    // ---------- SB4-007 autoconfigure package split ----------
    @Test
    void movedAutoconfigureImport_isFlagged() {
        String source = """
                package demo;
                import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
                import org.springframework.boot.autoconfigure.SpringBootApplication;
                @SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
                public class Sample {}
                """;
        List<io.quietstack.sb4.model.Finding> findings = RuleTestKit.java("SB4-007", source);
        assertOnly(findings, "SB4-007", 1);
        assertEquals(2, findings.get(0).line());
        assertTrue(findings.get(0).message().contains("org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration"));
    }

    @Test
    void rootPackageAutoconfigureImports_areNotFlagged() {
        String source = """
                package demo;
                import org.springframework.boot.autoconfigure.SpringBootApplication;
                import org.springframework.boot.autoconfigure.AutoConfigureBefore;
                import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
                @SpringBootApplication
                public class Sample {}
                """;
        assertNone(RuleTestKit.java("SB4-007", source));
    }

    // ---------- SB4-005 json-path dependency ----------
    @Test
    void jsonPathInTestWithoutDependency_isFlagged() {
        String test = """
                package demo;
                import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
                class SampleTest {
                    void check() { result.andExpect(jsonPath("$.status").exists()); }
                }
                """;
        List<io.quietstack.sb4.model.Finding> findings = RuleTestKit.scan("SB4-005", RuleTestKit.file(RuleTestKit.TEST_JAVA, test),
                RuleTestKit.file(RuleTestKit.POM, RuleTestKit.pomWith("spring-boot-starter-test")));
        assertOnly(findings, "SB4-005", 2);
        assertEquals(List.of(2, 4), lines(findings));
    }

    @Test
    void jsonPathWithDeclaredDependency_isNotFlagged() {
        String test = """
                package demo;
                import com.jayway.jsonpath.JsonPath;
                class SampleTest { void check() { JsonPath.parse("{}"); } }
                """;
        assertNone(RuleTestKit.scan("SB4-005", RuleTestKit.file(RuleTestKit.TEST_JAVA, test),
                RuleTestKit.file(RuleTestKit.POM, RuleTestKit.pomWith("spring-boot-starter-test", "com.jayway.jsonpath:json-path"))));
    }

    @Test
    void jsonPathInMainCode_isNotFlagged() {
        String main = """
                package demo;
                import com.jayway.jsonpath.JsonPath;
                public class Sample { Object read(String s) { return JsonPath.parse(s); } }
                """;
        assertNone(RuleTestKit.scan("SB4-005", RuleTestKit.file(RuleTestKit.MAIN_JAVA, main)));
    }
}
