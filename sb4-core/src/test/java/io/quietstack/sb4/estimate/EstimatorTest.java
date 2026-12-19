package io.quietstack.sb4.estimate;

import io.quietstack.sb4.inventory.ProjectFacts;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.EffortEstimate;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EstimatorTest {

    private static final RuleInfo P0_RULE = new RuleInfo("T-001", "p0", "p0", Category.JACKSON, Severity.P0, 0.5, "fix", null, "https://example.com");
    private static final RuleInfo P1_RULE = new RuleInfo("T-002", "p1", "p1", Category.SECURITY, Severity.P1, 1.0, "fix", null, "https://example.com");
    private static final RuleInfo P2_RULE = new RuleInfo("T-003", "p2", "p2", Category.VIRTUAL_THREADS, Severity.P2, 2.0, "fix", null, "https://example.com");

    private static Finding finding(RuleInfo rule) {
        return new Finding("", rule, rule.defaultSeverity(), "src/main/java/X.java", 1, "", "m");
    }

    private static ProjectFacts facts(int modules) {
        java.util.List<io.quietstack.sb4.inventory.PomModel> poms = new java.util.ArrayList<>();
        for (int i = 0; i < modules; i++) {
            poms.add(io.quietstack.sb4.inventory.PomParser.parse("m" + i + "/pom.xml", "<project><artifactId>m</artifactId></project>"));
        }
        return new ProjectFacts(poms, List.of(), Set.of(), 0, 0, null);
    }

    @Test
    void formulaCombinesFindingsModulesGuardsCiAndContingency() {
        // findings: 2 x 0.5 (P0) + 1 x 1.0 (P1) + 3 x 2.0 (P2) = 8.0 h
        // guards: 2 rules with P0/P1 -> 4.0 h; modules 2 -> 8.0 h; CI 8.0 h => subtotal 28.0 h
        // x 1.2 / 8 = 4.2 pd; low 3.8 (4.2*0.9=3.78 -> 3.8); high 4.8 (4.2*1.15=4.83 -> 4.8)
        List<Finding> findings = List.of(finding(P0_RULE), finding(P0_RULE), finding(P1_RULE), finding(P2_RULE), finding(P2_RULE), finding(P2_RULE));
        EffortEstimate estimate = Estimator.estimate(findings, facts(2));
        assertEquals(8.0, estimate.findingsHours(), 1e-9);
        assertEquals(8.0, estimate.moduleOverheadHours(), 1e-9);
        assertEquals(4.0, estimate.regressionGuardHours(), 1e-9);
        assertEquals(8.0, estimate.ciWaveHours(), 1e-9);
        assertEquals(28.0, estimate.subtotalHours(), 1e-9);
        assertEquals(1.2, estimate.contingencyMultiplier(), 1e-9);
        assertEquals(4.2, estimate.personDaysMostLikely(), 1e-9);
        assertEquals(3.8, estimate.personDaysLow(), 1e-9);
        assertEquals(4.8, estimate.personDaysHigh(), 1e-9);
        assertEquals(2, estimate.regressionGuards());
        assertEquals(1.0, estimate.hoursByCategory().get(Category.JACKSON), 1e-9);
        assertEquals(6.0, estimate.hoursByCategory().get(Category.VIRTUAL_THREADS), 1e-9);
    }

    @Test
    void waveDaysSumCategoriesPerWave() {
        List<Finding> findings = List.of(finding(P0_RULE), finding(P1_RULE), finding(P2_RULE));
        EffortEstimate estimate = Estimator.estimate(findings, facts(1));
        // wave 2 (jackson) = 0.5/8 = 0.1 + module overhead 4/8 = 0.5 -> 0.6
        assertEquals(0.6, Estimator.waveDays(estimate, 2), 1e-9);
        // wave 3 (security) = 1.0/8 = 0.1
        assertEquals(0.1, Estimator.waveDays(estimate, 3), 1e-9);
        // wave 0 = guards 4h + CI 8h = 12/8 = 1.5
        assertEquals(1.5, Estimator.waveDays(estimate, 0), 1e-9);
        // wave 4 (virtual threads) = 2.0/8 = 0.3
        assertEquals(0.3, Estimator.waveDays(estimate, 4), 1e-9);
        assertEquals(0.0, Estimator.waveDays(estimate, 1), 1e-9);
    }

    @Test
    void emptyProjectStillCountsOneModuleAndCiWave() {
        EffortEstimate estimate = Estimator.estimate(List.of(), facts(0));
        assertEquals(4.0, estimate.moduleOverheadHours());
        assertEquals(0, estimate.regressionGuards());
        assertTrue(estimate.personDaysMostLikely() > 0);
    }
}
