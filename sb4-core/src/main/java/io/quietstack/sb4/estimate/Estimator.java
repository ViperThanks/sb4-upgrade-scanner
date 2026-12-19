package io.quietstack.sb4.estimate;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import io.quietstack.sb4.inventory.ProjectFacts;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.EffortEstimate;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;

/**
 * Person-day estimator. Formula (hours): findings x unit hours + modules x 4 h + guards x 2 h + 8 h CI wave,
 * then x 1.2 contingency, / 8 h per person-day. One regression guard is counted per rule that produced a P0 or
 * P1 finding. Heuristic by design: it sizes the programme, it does not replace a plan.
 */
public final class Estimator {
    public static final double MODULE_OVERHEAD_HOURS = 4.0;
    public static final double GUARD_HOURS = 2.0;
    public static final double CI_WAVE_HOURS = 8.0;
    public static final double CONTINGENCY = 1.2;
    public static final double HOURS_PER_DAY = 8.0;
    public static final double LOW_FACTOR = 0.9;
    public static final double HIGH_FACTOR = 1.15;

    private Estimator() {
    }

    public static EffortEstimate estimate(List<Finding> findings, ProjectFacts facts) {
        double findingsHours = 0;
        Map<Category, Double> byCategory = new EnumMap<>(Category.class);
        Map<String, Boolean> guardRules = new TreeMap<>();
        for (Finding finding : findings) {
            findingsHours += finding.estimatedHours();
            byCategory.merge(finding.rule().category(), finding.estimatedHours(), Double::sum);
            if (finding.severity() == Severity.P0 || finding.severity() == Severity.P1) {
                guardRules.put(finding.rule().id(), Boolean.TRUE);
            }
        }
        int modules = facts.moduleCount();
        double moduleOverhead = modules * MODULE_OVERHEAD_HOURS;
        int guards = guardRules.size();
        double guardHours = guards * GUARD_HOURS;
        double subtotal = findingsHours + moduleOverhead + guardHours + CI_WAVE_HOURS;
        double mostLikely = round1(subtotal * CONTINGENCY / HOURS_PER_DAY);
        return new EffortEstimate(
                round1(findingsHours),
                round1(moduleOverhead),
                round1(guardHours),
                CI_WAVE_HOURS,
                round1(subtotal),
                CONTINGENCY,
                round1(mostLikely * LOW_FACTOR),
                mostLikely,
                round1(mostLikely * HIGH_FACTOR),
                guards,
                Map.copyOf(byCategory));
    }

    /** Person-days attributable to one remediation wave (hours of its categories / 8, before contingency). */
    public static double waveDays(EffortEstimate estimate, int wave) {
        double hours = 0;
        for (Category category : Category.values()) {
            if (category.wave() == wave) {
                hours += estimate.hoursByCategory().getOrDefault(category, 0.0);
            }
        }
        if (wave == 0) {
            hours += CI_WAVE_HOURS + estimate.regressionGuardHours();
        }
        if (wave == 2) {
            hours += estimate.moduleOverheadHours();
        }
        return round1(hours / HOURS_PER_DAY);
    }

    public static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
