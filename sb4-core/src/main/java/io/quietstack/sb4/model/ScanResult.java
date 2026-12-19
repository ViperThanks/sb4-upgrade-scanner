package io.quietstack.sb4.model;

import java.time.Instant;
import java.util.List;

import io.quietstack.sb4.inventory.ProjectFacts;

/** Complete result of one scan, ready to be rendered. */
public record ScanResult(
        String target,
        Instant generatedAt,
        String toolVersion,
        ScanProfile profile,
        int ruleCount,
        List<Finding> findings,
        SeverityCounts counts,
        EffortEstimate estimate,
        ProjectFacts facts) {

    public ScanResult {
        findings = List.copyOf(findings);
    }
}
