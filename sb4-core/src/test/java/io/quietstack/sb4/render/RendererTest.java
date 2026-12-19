package io.quietstack.sb4.render;

import io.quietstack.sb4.estimate.Estimator;
import io.quietstack.sb4.inventory.PomParser;
import io.quietstack.sb4.inventory.ProjectFacts;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.model.SeverityCounts;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RendererTest {

    private static ScanResult sample() {
        RuleInfo rule = new RuleInfo("SB4-999", "test-rule", "A <test> & \"rule\"", Category.JACKSON, Severity.P0, 0.5,
                "Escape <this> & that", "io.quietstack.sb4recipes.sb4-jackson-3", "https://example.com/ref");
        Finding finding = new Finding("F-00001", rule, Severity.P0, "src/main/java/demo/A.java", 12,
                "new ObjectMapper(); // \"quoted\"", "Why it breaks </script><script>alert(1)</script>");
        List<Finding> findings = List.of(finding);
        SeverityCounts counts = new SeverityCounts(findings);
        ProjectFacts facts = new ProjectFacts(List.of(PomParser.parse("pom.xml", "<project><artifactId>x</artifactId></project>")),
                List.of(), Set.of(), 1, 10, "pom.xml");
        return new ScanResult("sample/target", Instant.parse("2026-12-19T00:00:00Z"), "0.3.0", io.quietstack.sb4.model.ScanProfile.ALL, 1, findings, counts,
                Estimator.estimate(findings, facts), facts);
    }

    @Test
    void jsonWriterEscapesAndKeepsInsertionOrder() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("b", "quote \" backslash \\ newline\n </script> & <tag>");
        root.put("a", java.util.Arrays.asList(1, 2.5, true, false, null));
        root.put("nested", Map.of("k", "v"));
        String json = Json.write(root);
        assertTrue(json.startsWith("{\n  \"b\": \"quote \\\" backslash \\\\ newline\\n \\u003c/script\\u003e \\u0026 \\u003ctag\\u003e\",\n  \"a\": [\n    1,\n    2.5,\n    true,\n    false,\n    null\n  ],\n  \"nested\": {\n    \"k\": \"v\"\n  }\n}"), json);
        assertFalse(json.contains("</script>"));
    }

    @Test
    void jsonRendererProducesTheRequiredSchemaFields() {
        String json = JsonRenderer.render(sample());
        for (String field : List.of("\"id\"", "\"ruleId\"", "\"severity\"", "\"category\"", "\"file\"", "\"line\"", "\"snippet\"",
                "\"remediation\"", "\"estimatedHours\"", "\"message\"", "\"recipe\"", "\"schema\"", "\"counts\"", "\"estimate\"")) {
            assertTrue(json.contains(field), field);
        }
        assertTrue(json.contains("\"ruleId\": \"SB4-999\""));
        assertTrue(json.contains("\"severity\": \"P0\""));
        assertTrue(json.contains("\"category\": \"jackson\""));
        assertTrue(json.contains("\"profile\": \"all\""));
        assertFalse(json.contains("\n  \"message\": \"Why"), "no raw newline inside a string value");
    }

    @Test
    void markdownSummaryContainsVerdictCountsWavesAndEscapesPipes() {
        String md = MarkdownRenderer.executiveSummary(sample());
        assertTrue(md.contains("**NO-GO** until all 1 P0 blockers are closed"));
        assertTrue(md.contains("| P0 | 1 |"));
        assertTrue(md.contains("| SB4-999 `test-rule` | A <test> & \"rule\" | 1 | 1 |"));
        assertTrue(md.contains("## Remediation waves"));
        assertTrue(md.contains("| W3 Spring Security 7 |"));
        String cards = MarkdownRenderer.findingsCards(sample());
        assertTrue(cards.contains("### F-00001 · SB4-999 · P0 · jackson · `src/main/java/demo/A.java:12`"));
        assertTrue(cards.contains("```java\nnew ObjectMapper(); // \"quoted\"\n```"));
    }

    @Test
    void htmlIsSelfContainedAndEscapesScriptInjection() {
        String html = HtmlRenderer.render(sample());
        assertTrue(html.contains("<!doctype html>"));
        assertTrue(html.contains("<style>") && html.contains("<script>"));
        assertFalse(html.contains("src=\"http"), "no external resources");
        assertFalse(html.contains("href=\"http"), "no external stylesheets");
        assertFalse(html.contains("</script><script>alert(1)</script>"), "script injection must be neutralised");
        assertTrue(html.contains("\\u003c/script\\u003e\\u003cscript\\u003ealert(1)\\u003c/script\\u003e"));
        assertTrue(html.contains("const FINDINGS = ["));
        assertTrue(html.contains("const RULES = {"));
        assertTrue(html.contains("P0 compile / start"));
    }

    @Test
    void reportFormatParsingRejectsUnknownValues() {
        assertEquals(ReportFormat.MD, ReportFormat.fromId(" MD "));
        try {
            ReportFormat.fromId("xml");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("xml"));
        }
    }
}
