package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JakartaAndPersistenceRulesTest {

    // ---------- SB4-024 javax remnants ----------
    @Test
    void javaEeJavaxImports_areFlaggedButJdkPackagesAreNot() {
        String source = """
                package demo;
                import javax.servlet.http.HttpServletRequest;
                import javax.annotation.PostConstruct;
                import javax.validation.constraints.NotNull;
                import javax.sql.DataSource;
                import javax.annotation.processing.SupportedAnnotationTypes;
                import jakarta.persistence.Entity;
                public class Sample {}
                """;
        List<Finding> findings = RuleTestKit.java("SB4-024", source);
        assertOnly(findings, "SB4-024", 3);
        assertEquals(List.of(2, 3, 4), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("jakarta.servlet"));
    }

    @Test
    void jakartaImports_areNotFlagged() {
        String source = """
                package demo;
                import jakarta.servlet.http.HttpServletRequest;
                import jakarta.annotation.PostConstruct;
                import jakarta.validation.constraints.NotNull;
                public class Sample {}
                """;
        assertNone(RuleTestKit.java("SB4-024", source));
    }

    // ---------- SB4-025 Hibernate 7 removed API ----------
    @Test
    void hibernate6Patterns_areFlagged() {
        String source = """
                package demo;
                import org.hibernate.Session;
                import org.hibernate.annotations.Type;
                public class Sample {
                    @Type(type = "json")
                    private String payload;
                    @Type(org.hibernate.type.StringType.class)
                    private String other;
                    void work(Session session) {
                        session.doWork(c -> c.createStatement());
                        session.doReturningWork(c -> null);
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-025", source);
        // @Type(type=...) at line 5; doWork line 10; doReturningWork line 11; the typed @Type(...) at line 7 is the modern form
        assertOnly(findings, "SB4-025", 3);
        assertEquals(List.of(5, 10, 11), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(1).message().contains("removed in Hibernate 7"));
    }

    @Test
    void modernJpa_isNotFlagged() {
        String source = """
                package demo;
                import jakarta.persistence.EntityManager;
                import org.hibernate.annotations.JdbcTypeCode;
                import org.hibernate.type.SqlTypes;
                public class Sample {
                    @JdbcTypeCode(SqlTypes.JSON)
                    private String payload;
                    void work(EntityManager em) { em.createQuery("select 1"); }
                }
                """;
        assertNone(RuleTestKit.java("SB4-025", source));
    }

    // ---------- SB4-026 deprecated JPA properties ----------
    @Test
    void deprecatedJpaProperties_areP2InYamlAndProperties() {
        String yaml = """
                spring:
                  jpa:
                    properties:
                      hibernate:
                        dialect: org.hibernate.dialect.PostgreSQLDialect
                        id:
                          new_generator_mappings: false
                """;
        List<Finding> findings = RuleTestKit.yaml("SB4-026", yaml);
        assertOnly(findings, "SB4-026", 2);
        assertEquals(List.of(5, 7), lines(findings));
        assertEquals(Severity.P2, findings.get(0).severity());

        List<Finding> fromProperties = RuleTestKit.properties("SB4-026",
                "spring.jpa.properties.hibernate.transaction.jta_platform=com.acme.Jta\nspring.jpa.open-in-view=false\n");
        assertOnly(fromProperties, "SB4-026", 1);
        assertEquals(1, fromProperties.get(0).line());
    }

    @Test
    void validJpaProperties_areNotFlagged() {
        String yaml = """
            spring:
              jpa:
                hibernate:
                  ddl-auto: validate
                properties:
                  hibernate:
                    query:
                      fail_on_pagination_over_collection_fetch: true
            """;
        assertNone(RuleTestKit.yaml("SB4-026", yaml));
    }

    // ---------- SB4-037 JPA open-in-view ----------
    @Test
    void dataJpaWithoutExplicitOpenInViewFalse_isP2AtTheConfigFile() {
        String pom = RuleTestKit.pomWith("spring-boot-starter-data-jpa");
        List<Finding> findings = RuleTestKit.scan("SB4-037", RuleTestKit.file(RuleTestKit.YAML,
                "spring:\n  jpa:\n    hibernate:\n      ddl-auto: validate\n"), RuleTestKit.file(RuleTestKit.POM, pom));
        assertOnly(findings, "SB4-037", 1);
        assertEquals(1, findings.get(0).line());
        assertEquals(Severity.P2, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("spring.jpa.open-in-view"), findings.get(0).message());
    }

    @Test
    void explicitOpenInViewTrueIsReportedAtItsLineAndFalseSilencesTheRule() {
        String pom = RuleTestKit.pomWith("spring-boot-starter-data-jpa");
        List<Finding> explicitTrue = RuleTestKit.scan("SB4-037", RuleTestKit.file(RuleTestKit.YAML,
                "spring:\n  jpa:\n    open-in-view: true\n"), RuleTestKit.file(RuleTestKit.POM, pom));
        assertOnly(explicitTrue, "SB4-037", 1);
        assertEquals(3, explicitTrue.get(0).line());
        assertTrue(explicitTrue.get(0).message().contains("explicitly set to 'true'"), explicitTrue.get(0).message());

        List<Finding> explicitFalse = RuleTestKit.scan("SB4-037", RuleTestKit.file(RuleTestKit.YAML,
                "spring:\n  jpa:\n    open-in-view: false\n"), RuleTestKit.file(RuleTestKit.POM, pom));
        assertNone(explicitFalse);

        List<Finding> propsFalse = RuleTestKit.scan("SB4-037", RuleTestKit.file(RuleTestKit.PROPERTIES,
                "spring.jpa.open-in-view=false\n"), RuleTestKit.file(RuleTestKit.POM, pom));
        assertNone(propsFalse);

        List<Finding> noDataJpa = RuleTestKit.scan("SB4-037", RuleTestKit.file(RuleTestKit.YAML,
                "spring:\n  application:\n    name: demo\n"), RuleTestKit.file(RuleTestKit.POM, RuleTestKit.pomWith("spring-boot-starter-web")));
        assertNone(noDataJpa, "only projects with spring-boot-starter-data-jpa are checked");
    }

    @Test
    void openInViewFallsBackToTheBuildFileWhenThereIsNoApplicationConfig() {
        String pom = RuleTestKit.pomWith("spring-boot-starter-data-jpa");
        List<Finding> findings = RuleTestKit.scan("SB4-037",
                RuleTestKit.file(RuleTestKit.POM, pom),
                RuleTestKit.file("deploy/deployment.yaml", "spring.jpa.open-in-view: false\n"));
        assertOnly(findings, "SB4-037", 1);
        assertEquals(RuleTestKit.POM, findings.get(0).file(), "a non-application YAML does not satisfy the check");
        assertEquals(1, findings.get(0).line());
        assertNone(RuleTestKit.scan("SB4-037", RuleTestKit.file("deploy/deployment.yaml", "spring.jpa.open-in-view: false\n"),
                RuleTestKit.file(RuleTestKit.POM, pom)), "the non-application YAML is not the anchor");
    }

}
