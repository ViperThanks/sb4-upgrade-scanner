package io.quietstack.sb4.model;

import java.util.Objects;

/**
 * One concrete occurrence of a rule in a file.
 *
 * @param id       deterministic identifier assigned after sorting, e.g. {@code F-000042}; empty until assigned
 * @param rule     rule metadata
 * @param severity severity of this occurrence (may differ from the rule default when project facts narrow it)
 * @param file     path relative to the scan root, never absolute
 * @param line     1-based line number, {@code 0} for project-level findings
 * @param snippet  trimmed source line (comments kept, truncated to a sane width)
 * @param message  why this occurrence matters
 */
public record Finding(
        String id,
        RuleInfo rule,
        Severity severity,
        String file,
        int line,
        String snippet,
        String message) {

    public Finding {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(message, "message");
        snippet = snippet == null ? "" : snippet;
    }

    public Finding withId(String newId) {
        return new Finding(newId, rule, severity, file, line, snippet, message);
    }

    public double estimatedHours() {
        return rule.unitHours();
    }

    public boolean isProjectLevel() {
        return line == 0;
    }
}
