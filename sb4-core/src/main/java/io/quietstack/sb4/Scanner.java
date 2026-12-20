package io.quietstack.sb4;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import io.quietstack.sb4.estimate.Estimator;
import io.quietstack.sb4.inventory.InventoryBuilder;
import io.quietstack.sb4.inventory.ProjectFacts;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.ScanProfile;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.SeverityCounts;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.rules.RuleCatalog;
import io.quietstack.sb4.rules.Rule.ScanContext;
import io.quietstack.sb4.source.ProjectLoader;
import io.quietstack.sb4.source.ProjectScan;
import io.quietstack.sb4.source.SourceFile;

/**
 * Facade: load a repository, run every rule, sort and number the findings deterministically, estimate effort.
 * The only non-deterministic field is {@code generatedAt}, which comes from the injected {@link Clock}.
 */
public final class Scanner {
    private static final Comparator<Finding> ORDER = Comparator
            .comparingInt((Finding f) -> f.severity().rank())
            .thenComparing(f -> f.rule().id())
            .thenComparing(Finding::file)
            .thenComparingInt(Finding::line)
            .thenComparing(Finding::message);

    private final List<Rule> rules;
    private final Clock clock;

    public Scanner() {
        this(RuleCatalog.all(), Clock.systemUTC());
    }

    public Scanner(List<Rule> rules, Clock clock) {
        this.rules = List.copyOf(rules);
        this.clock = clock;
    }

    /** Full-catalog scan (profile {@code all}). */
    public ScanResult scan(Path root, String displayTarget) throws IOException {
        return scan(root, displayTarget, ScanProfile.ALL);
    }

    public ScanResult scan(Path root, String displayTarget, ScanProfile profile) throws IOException {
        ProjectScan project = ProjectLoader.load(root);
        ProjectFacts facts = InventoryBuilder.build(project);
        List<Rule> active = new ArrayList<>();
        for (Rule rule : rules) {
            if (profile.accepts(rule.id())) {
                active.add(rule);
            }
        }
        List<Finding> collected = new ArrayList<>();
        for (Rule rule : active) {
            for (SourceFile file : project.files()) {
                if (!rule.targets().contains(file.kind())) {
                    continue;
                }
                collected.addAll(rule.scan(new ScanContext(project, facts, file)));
            }
        }
        collected.sort(ORDER);
        List<Finding> numbered = new ArrayList<>(collected.size());
        int sequence = 1;
        for (Finding finding : collected) {
            numbered.add(finding.withId(String.format("F-%05d", sequence++)));
        }
        SeverityCounts counts = new SeverityCounts(numbered);
        return new ScanResult(displayTarget, Instant.now(clock), Version.VERSION, profile, active.size(), numbered, counts,
                Estimator.estimate(numbered, facts), facts, project.unreadable());
    }
}
