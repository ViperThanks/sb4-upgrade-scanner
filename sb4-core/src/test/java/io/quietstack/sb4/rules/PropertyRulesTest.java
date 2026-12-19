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

class PropertyRulesTest {

    @Test
    void movedAndRemovedBoot4Properties_areP1() {
        String yaml = """
                spring:
                  resources:
                    cache:
                      cachecontrol:
                        max-age: 3600
                  mvc:
                    static-path-pattern: /static/**
                    locale: de_DE
                server:
                  max-http-header-size: 32KB
                  tomcat:
                    max-http-form-post-size: 4MB
                """;
        List<Finding> findings = RuleTestKit.yaml("SB4-027", yaml);
        assertOnly(findings, "SB4-027", 5);
        assertEquals(List.of(5, 7, 8, 10, 12), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("spring.web.resources.cache.cachecontrol.max-age"));
        assertTrue(findings.get(1).message().contains("spring.web.resources.static-path-pattern"));
        assertTrue(findings.get(4).message().contains("removed in Boot 4"));
    }

    @Test
    void boot4Properties_andUnrelatedKeys_areNotFlagged() {
        String yaml = """
                spring:
                  web:
                    resources:
                      cache:
                        cachecontrol:
                          max-age: 3600
                    static-path-pattern: /static/**
                  datasource:
                    url: jdbc:postgresql://db.example.com:5432/app
                server:
                  max-http-request-header-size: 32KB
                """;
        assertNone(RuleTestKit.yaml("SB4-027", yaml));
    }

    @Test
    void propertiesFilesAndComments_areHandled() {
        String properties = """
                # moved keys in a properties file
                spring.mvc.locale-resolver=fixed
                spring.mvc.pathmatch.matching-strategy=ant_path_matcher
                server.port=8080
                """;
        List<Finding> findings = RuleTestKit.properties("SB4-027", properties);
        assertOnly(findings, "SB4-027", 2);
        assertEquals(List.of(2, 3), lines(findings));
    }

    @Test
    void commentedOutKeys_areNotFlagged() {
        String yaml = """
                spring:
                #  mvc:
                #    static-path-pattern: /static/**
                  application:
                    name: demo
                """;
        assertNone(RuleTestKit.yaml("SB4-027", yaml));
    }
}
