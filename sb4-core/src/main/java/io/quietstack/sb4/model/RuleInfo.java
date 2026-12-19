package io.quietstack.sb4.model;

/**
 * Immutable metadata of a rule.
 *
 * @param id             stable rule id, e.g. {@code SB4-008}
 * @param name           short machine-friendly name, e.g. {@code jackson2-imports}
 * @param title          one-line human title
 * @param category       category used for grouping, filtering and wave planning
 * @param defaultSeverity severity assigned unless the rule narrows it from project facts
 * @param unitHours      effort per finding used by the estimator (hours)
 * @param remediation    actionable fix text (rendered in every report format)
 * @param recipe         OpenRewrite recipe that automates the fix, or {@code null} when manual
 * @param reference      documentation URL for the underlying breaking change
 */
public record RuleInfo(
        String id,
        String name,
        String title,
        Category category,
        Severity defaultSeverity,
        double unitHours,
        String remediation,
        String recipe,
        String reference) {

    public RuleInfo {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("rule id must not be blank");
        }
        if (unitHours < 0) {
            throw new IllegalArgumentException("unitHours must be >= 0 for " + id);
        }
    }
}
