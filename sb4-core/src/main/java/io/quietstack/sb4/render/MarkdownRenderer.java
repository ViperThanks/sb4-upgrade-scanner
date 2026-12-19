package io.quietstack.sb4.render;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import io.quietstack.sb4.Version;
import io.quietstack.sb4.estimate.Estimator;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.EffortEstimate;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.Facts;

/** {@code executive-summary.md} and {@code findings.md}. */
public final class MarkdownRenderer {
    private MarkdownRenderer() {
    }

    public static String executiveSummary(ScanResult result) {
        StringBuilder sb = new StringBuilder();
        int p0 = result.counts().get(Severity.P0);
        int p1 = result.counts().get(Severity.P1);
        int p2 = result.counts().get(Severity.P2);
        sb.append("# Executive Summary — Spring Boot 4 Readiness\n\n");
        sb.append("Scan target: `").append(result.target()).append("` · Generated: ").append(result.generatedAt())
                .append(" · Tool: ").append(Version.toolVersion())
                .append(" · Rules: ").append(result.ruleCount()).append(" (profile: ").append(result.profile().id()).append(")")
                .append(" · Facts verified on: ").append(Facts.VERIFIED_ON).append("\n\n");

        String verdict = p0 == 0 ? "**GO-WITH-CONDITIONS**: no P0 blockers; clear the P1 behaviour changes before merging the Boot 4 branch."
                : "**NO-GO** until all " + p0 + " P0 blockers are closed.";
        sb.append("## Verdict\n\n").append(verdict).append("\n\n");

        sb.append("## Severity counts\n\n");
        sb.append("| Severity | Count | Meaning |\n|---|---|---|\n");
        for (Severity severity : Severity.values()) {
            sb.append("| ").append(severity).append(" | ").append(result.counts().get(severity)).append(" | ").append(severity.meaning()).append(" |\n");
        }
        sb.append("| **Total** | **").append(result.counts().total()).append("** | across ")
                .append(result.findings().stream().map(Finding::file).distinct().count()).append(" files |\n\n");

        sb.append("## P0 blockers (by rule)\n\n");
        if (p0 == 0) {
            sb.append("_None._\n\n");
        } else {
            sb.append("| Rule | Title | Files | Occurrences |\n|---|---|---|---|\n");
            for (Map.Entry<RuleInfo, List<Finding>> entry : byRule(result, Severity.P0).entrySet()) {
                List<Finding> findings = entry.getValue();
                long files = findings.stream().map(Finding::file).distinct().count();
                sb.append("| ").append(entry.getKey().id()).append(" `").append(entry.getKey().name()).append("` | ")
                        .append(escape(entry.getKey().title())).append(" | ").append(files).append(" | ").append(findings.size()).append(" |\n");
            }
            sb.append('\n');
        }

        EffortEstimate estimate = result.estimate();
        sb.append("## Effort estimate\n\n");
        sb.append("- Findings effort: ").append(estimate.findingsHours()).append(" h · module overhead: ")
                .append(estimate.moduleOverheadHours()).append(" h (").append(result.facts().moduleCount()).append(" module(s)) · regression guards: ")
                .append(estimate.regressionGuardHours()).append(" h (").append(estimate.regressionGuards()).append(" guards) · CI wave: ")
                .append(estimate.ciWaveHours()).append(" h\n");
        sb.append("- Subtotal ").append(estimate.subtotalHours()).append(" h × ").append(estimate.contingencyMultiplier())
                .append(" contingency ÷ 8 h/person-day\n");
        sb.append("- **").append(estimate.personDaysMostLikely()).append(" person-days** (range ")
                .append(estimate.personDaysLow()).append("–").append(estimate.personDaysHigh()).append("), excluding product decisions and code review\n\n");

        sb.append("## Remediation waves\n\n");
        sb.append("| Wave | Goal | Exit criteria | Est. days |\n|---|---|---|---|\n");
        sb.append("| W0 Prep | Measurable baseline | `mvn -B verify` green; ").append(Version.TOOL_NAME).append(" in CI as a warning job; regression guards written | ")
                .append(Estimator.waveDays(estimate, 0)).append(" |\n");
        sb.append("| W1 Boot 3.5 latest + JDK 21 baseline | Last 3.x step | Parent at 3.5.x; `spring-boot-properties-migrator` reports zero deprecated keys (SB4-026/027); ")
                .append("release 21, removed JVM flags/APIs gone, `spring.factories` migrated (JDK-001..020) | ")
                .append(Estimator.waveDays(estimate, 1)).append(" |\n");
        sb.append("| W2 Boot 4.0 → 4.x + Jackson 3 | Compile + context start | Starters renamed (SB4-001..004), Jackson 3 imports/APIs done (SB4-008..014, 035), `@MockitoBean` everywhere (SB4-015/016) | ")
                .append(Estimator.waveDays(estimate, 2)).append(" |\n");
        sb.append("| W3 Spring Security 7 | Authorization parity | Lambda DSL only (SB4-017..023); MockMvc authz matrix green per chain | ")
                .append(Estimator.waveDays(estimate, 3)).append(" |\n");
        sb.append("| W4 Java 25 + virtual threads | Runtime | Pool sized, ThreadLocal/MDC cleaned, platform pools justified (SB4-028..031) | ")
                .append(Estimator.waveDays(estimate, 4)).append(" |\n\n");

        sb.append("## Findings by category\n\n");
        sb.append("| Category | P0 | P1 | P2 | Wave |\n|---|---|---|---|---|\n");
        Map<Category, Map<Severity, Integer>> grid = categoryGrid(result);
        for (Category category : Category.values()) {
            Map<Severity, Integer> row = grid.getOrDefault(category, Map.of());
            if (row.isEmpty()) {
                continue;
            }
            sb.append("| ").append(category.title()).append(" | ").append(row.getOrDefault(Severity.P0, 0))
                    .append(" | ").append(row.getOrDefault(Severity.P1, 0)).append(" | ").append(row.getOrDefault(Severity.P2, 0))
                    .append(" | W").append(category.wave()).append(" |\n");
        }
        sb.append("\n## Per-file concentration\n\n| File | P0 | P1 | P2 |\n|---|---|---|---|\n");
        TreeMap<String, int[]> perFile = new TreeMap<>();
        for (Finding finding : result.findings()) {
            int[] cells = perFile.computeIfAbsent(finding.file(), k -> new int[3]);
            cells[finding.severity().rank()]++;
        }
        int shown = 0;
        for (Map.Entry<String, int[]> entry : perFile.entrySet()) {
            if (shown++ >= 25) {
                sb.append("| _…_ | | | |\n");
                break;
            }
            int[] cells = entry.getValue();
            sb.append("| `").append(entry.getKey()).append("` | ").append(cells[0]).append(" | ").append(cells[1]).append(" | ").append(cells[2]).append(" |\n");
        }
        sb.append("\n> Static readiness heuristics: pair every wave with the full test suite and a compile probe on a throwaway branch.\n");
        return sb.toString();
    }

    public static String findingsCards(ScanResult result) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Findings — ").append(result.target()).append("\n\n");
        sb.append("Sorted P0 → P1 → P2, then rule, file and line. Rule metadata (remediation, recipe) is repeated on every card.\n\n");
        for (Finding finding : result.findings()) {
            RuleInfo rule = finding.rule();
            sb.append("### ").append(finding.id()).append(" · ").append(rule.id()).append(" · ").append(finding.severity())
                    .append(" · ").append(rule.category().id()).append(" · `").append(finding.file());
            if (!finding.isProjectLevel()) {
                sb.append(':').append(finding.line());
            }
            sb.append("`\n\n");
            if (!finding.snippet().isEmpty()) {
                sb.append("```java\n").append(finding.snippet()).append("\n```\n\n");
            }
            sb.append("**Message.** ").append(escape(finding.message())).append("\n\n");
            sb.append("**Remediation.** ").append(escape(rule.remediation())).append("\n\n");
            sb.append("**Automation.** ").append(rule.recipe() == null ? "manual" : "`" + rule.recipe() + "`").append(" · ");
            sb.append("**Effort.** ").append(finding.estimatedHours()).append(" h · **Ref.** ").append(rule.reference()).append("\n\n");
        }
        return sb.toString();
    }

    private static Map<RuleInfo, List<Finding>> byRule(ScanResult result, Severity severity) {
        Map<RuleInfo, List<Finding>> grouped = new LinkedHashMap<>();
        for (Finding finding : result.findings()) {
            if (finding.severity() == severity) {
                grouped.computeIfAbsent(finding.rule(), r -> new ArrayList<>()).add(finding);
            }
        }
        return grouped;
    }

    private static Map<Category, Map<Severity, Integer>> categoryGrid(ScanResult result) {
        Map<Category, Map<Severity, Integer>> grid = new EnumMap<>(Category.class);
        for (Finding finding : result.findings()) {
            grid.computeIfAbsent(finding.rule().category(), c -> new EnumMap<>(Severity.class))
                    .merge(finding.severity(), 1, Integer::sum);
        }
        return grid;
    }

    static String escape(String value) {
        return value.replace("|", "\\|").replace("\n", " ");
    }
}
