package io.quietstack.sb4.model;

import java.util.Locale;

/**
 * Severity of a finding, ordered from most to least urgent.
 *
 * <ul>
 *   <li>P0 — the upgrade fails to compile or the application context cannot start.</li>
 *   <li>P1 — compiles, but runtime behaviour changes (JSON contracts, authorization matching,
 *       thread pinning, ThreadLocal bleed, silently ignored properties).</li>
 *   <li>P2 — maintenance risk or deprecated-but-working API.</li>
 * </ul>
 */
public enum Severity {
    P0("Compile failure or context cannot start"),
    P1("Compiles, but runtime behaviour changes"),
    P2("Maintenance risk or deprecated API");

    private final String meaning;

    Severity(String meaning) {
        this.meaning = meaning;
    }

    public String meaning() {
        return meaning;
    }

    /** Lower rank is more severe. */
    public int rank() {
        return ordinal();
    }

    public static Severity fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("severity must not be null");
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!normalized.startsWith("P")) {
            normalized = "P" + normalized;
        }
        for (Severity severity : values()) {
            if (severity.name().equals(normalized)) {
                return severity;
            }
        }
        throw new IllegalArgumentException("Unknown severity: " + value + " (expected P0, P1 or P2)");
    }
}
