package io.quietstack.sb4.model;

import java.time.Instant;
import java.util.List;

import io.quietstack.sb4.inventory.ProjectFacts;

/**
 * Complete result of one scan, ready to be rendered.
 *
 * @param unreadable repository-relative entries (with the reason) the loader skipped because they could not be read;
 *                   diagnostics only, never rendered into the reports
 */
public record ScanResult(
        String target,
        Instant generatedAt,
        String toolVersion,
        ScanProfile profile,
        int ruleCount,
        List<Finding> findings,
        SeverityCounts counts,
        EffortEstimate estimate,
        ProjectFacts facts,
        List<String> unreadable) {

    public ScanResult(String target, Instant generatedAt, String toolVersion, ScanProfile profile, int ruleCount,
                      List<Finding> findings, SeverityCounts counts, EffortEstimate estimate, ProjectFacts facts) {
        this(target, generatedAt, toolVersion, profile, ruleCount, findings, counts, estimate, facts, List.of());
    }

    public ScanResult {
        findings = List.copyOf(findings);
        unreadable = unreadable == null ? List.of() : List.copyOf(unreadable);
    }
}
