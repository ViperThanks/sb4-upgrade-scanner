package io.quietstack.sb4.model;

import java.util.Map;

/**
 * Effort estimate in person-days (1 pd = 8 focused hours). The numbers are heuristics that combine
 * per-finding unit hours with fixed programme overhead; they are meant for planning, not bidding.
 *
 * @param findingsHours       sum of per-finding unit hours
 * @param moduleOverheadHours build, smoke test and PR hygiene per Maven module (4 h each)
 * @param regressionGuardHours one guard per rule that produced P0/P1 findings (2 h each)
 * @param ciWaveHours         fixed CI wave budget (8 h)
 * @param subtotalHours       sum of the four components above
 * @param contingencyMultiplier applied to the subtotal (1.2)
 * @param personDaysLow       mostLikely x 0.9
 * @param personDaysMostLikely subtotal x contingency / 8
 * @param personDaysHigh      mostLikely x 1.15
 * @param regressionGuards    number of regression guards assumed
 * @param hoursByCategory     findings hours grouped by category (drives the wave table)
 */
public record EffortEstimate(
        double findingsHours,
        double moduleOverheadHours,
        double regressionGuardHours,
        double ciWaveHours,
        double subtotalHours,
        double contingencyMultiplier,
        double personDaysLow,
        double personDaysMostLikely,
        double personDaysHigh,
        int regressionGuards,
        Map<Category, Double> hoursByCategory) {
}
