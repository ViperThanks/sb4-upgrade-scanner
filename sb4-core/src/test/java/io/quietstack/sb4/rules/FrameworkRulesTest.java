package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.POM;
import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.file;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FrameworkRulesTest {

    private static final String CONTROLLER = """
            package demo;
            import org.springframework.web.bind.annotation.GetMapping;
            import org.springframework.web.bind.annotation.PathVariable;
            import org.springframework.web.bind.annotation.RequestParam;
            public class Sample {
                @GetMapping("/{id}")
                public String bare(@PathVariable Long id, @RequestParam String q) { return ""; }
                @GetMapping("/named")
                public String named(@PathVariable(name = "id") Long id, @RequestParam(value = "q") String q) { return ""; }
            }
            """;

    private static final String POM_WITHOUT_PARAMETERS_FLAG = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>demo</groupId>
              <artifactId>demo</artifactId>
              <version>1.0.0</version>
              <build>
                <plugins>
                  <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-compiler-plugin</artifactId>
                    <configuration><release>17</release></configuration>
                  </plugin>
                </plugins>
              </build>
            </project>
            """;

    // ---------- SB4-032 ----------
    @Test
    void bareParamAnnotationsWithoutParametersFlag_areP0() {
        List<Finding> findings = RuleTestKit.scan("SB4-032", file(RuleTestKit.MAIN_JAVA, CONTROLLER), file(POM, POM_WITHOUT_PARAMETERS_FLAG));
        assertOnly(findings, "SB4-032", 2);
        assertEquals(List.of(7, 7), lines(findings));
        assertEquals(Severity.P0, findings.get(0).severity());
    }

    @Test
    void bootParentOrExplicitParametersFlagOrNamedAnnotations_areNotFlagged() {
        String bootParentPom = POM_WITHOUT_PARAMETERS_FLAG.replace("<version>1.0.0</version>",
                "<version>1.0.0</version>\n  <parent><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-parent</artifactId><version>3.2.0</version></parent>");
        assertNone(RuleTestKit.scan("SB4-032", file(RuleTestKit.MAIN_JAVA, CONTROLLER), file(POM, bootParentPom)));

        String explicitFlag = POM_WITHOUT_PARAMETERS_FLAG.replace("<release>17</release>", "<release>17</release><parameters>true</parameters>");
        assertNone(RuleTestKit.scan("SB4-032", file(RuleTestKit.MAIN_JAVA, CONTROLLER), file(POM, explicitFlag)));

        String onlyNamed = CONTROLLER.substring(0, CONTROLLER.indexOf("@GetMapping(\"/{id}\")")) + "}\n";
        assertNone(RuleTestKit.scan("SB4-032", file(RuleTestKit.MAIN_JAVA, onlyNamed), file(POM, POM_WITHOUT_PARAMETERS_FLAG)));
    }

    // ---------- SB4-033 ----------
    @Test
    void framework6Deprecations_areP0() {
        String source = """
                package demo;
                import org.springframework.http.client.Netty4ClientHttpRequestFactory;
                import org.springframework.core.LocalVariableTableParameterNameDiscoverer;
                public class Sample {
                    void config(org.springframework.web.servlet.config.annotation.PathMatchConfigurer configurer) {
                        configurer.setUseSuffixPatternMatch(false);
                        configurer.setUseTrailingSlashMatch(true);
                        configurer.setPathMatcher(null);
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-033", source);
        assertOnly(findings, "SB4-033", 4);
        assertEquals(List.of(2, 3, 6, 7), lines(findings));
        assertEquals(Severity.P0, findings.get(0).severity());
    }

    @Test
    void framework7Factories_areNotFlagged() {
        String source = """
                package demo;
                import org.springframework.http.client.JdkClientHttpRequestFactory;
                public class Sample {
                    Object factory() { return new JdkClientHttpRequestFactory(); }
                }
                """;
        assertNone(RuleTestKit.java("SB4-033", source));
    }
}
