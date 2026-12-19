package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestingRulesTest {

    // ---------- SB4-015 ----------
    @Test
    void mockBeanImportAndUsages_areP0() {
        String source = """
                package demo;
                import org.springframework.boot.test.mock.mockito.MockBean;
                import org.springframework.boot.test.context.SpringBootTest;
                @SpringBootTest
                class SampleTest {
                    @MockBean
                    private OrderService orders;
                    @MockBean(name = "reportRepository")
                    private ReportRepository reports;
                }
                interface OrderService {}
                interface ReportRepository {}
                """;
        List<Finding> findings = RuleTestKit.test("SB4-015", source);
        assertOnly(findings, "SB4-015", 3);
        assertEquals(List.of(2, 6, 8), RuleTestKit.lines(findings));
        assertEquals(Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(2).message().contains("name = \"reportRepository\""));
    }

    @Test
    void mockitoBean_isNotFlagged() {
        String source = """
                package demo;
                import org.springframework.test.context.bean.override.mockito.MockitoBean;
                class SampleTest {
                    @MockitoBean
                    private OrderService orders;
                }
                interface OrderService {}
                """;
        assertNone(RuleTestKit.test("SB4-015", source));
    }

    @Test
    void commentedMockBean_isNotFlagged() {
        String source = """
                package demo;
                class SampleTest {
                    // @MockBean private OrderService legacy;
                    String doc = "@MockBean in a string";
                }
                """;
        assertNone(RuleTestKit.test("SB4-015", source));
    }

    // ---------- SB4-016 ----------
    @Test
    void spyBeanImportAndUsage_areP0() {
        String source = """
                package demo;
                import org.springframework.boot.test.mock.mockito.SpyBean;
                class SampleTest {
                    @SpyBean
                    private NotificationService notifications;
                }
                interface NotificationService {}
                """;
        List<Finding> findings = RuleTestKit.test("SB4-016", source);
        assertOnly(findings, "SB4-016", 2);
        assertEquals(List.of(2, 4), RuleTestKit.lines(findings));
    }

    @Test
    void mockitoSpyBean_isNotFlagged() {
        String source = """
                package demo;
                import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
                class SampleTest { @MockitoSpyBean private NotificationService notifications; }
                interface NotificationService {}
                """;
        assertNone(RuleTestKit.test("SB4-016", source));
    }
}
