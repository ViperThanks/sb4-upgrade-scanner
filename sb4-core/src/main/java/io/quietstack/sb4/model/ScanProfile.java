package io.quietstack.sb4.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Scan profile: which rule family runs. {@code all} (the default) covers the whole migration funnel,
 * {@code sb4} runs only the Spring Boot 3 → 4 rules ({@code SB4-*}) and {@code jdk8-to-25} only the
 * JDK 8 → 21/25 runtime rules ({@code JDK-*}). Profiles filter by rule id prefix, so they stay stable as
 * rules are added.
 */
public enum ScanProfile {
    ALL("all", "all rules: Spring Boot 3 → 4 and JDK 8 → 21/25"),
    SB4("sb4", "Spring Boot 3 → 4 rules only (SB4-*)"),
    JDK8_TO_25("jdk8-to-25", "JDK 8 → 21/25 runtime rules only (JDK-*)");

    private final String id;
    private final String description;

    ScanProfile(String id, String description) {
        this.id = id;
        this.description = description;
    }

    /** Stable identifier used on the command line and in the JSON output. */
    public String id() {
        return id;
    }

    public String description() {
        return description;
    }

    public boolean accepts(String ruleId) {
        return switch (this) {
            case ALL -> true;
            case SB4 -> ruleId.startsWith("SB4-");
            case JDK8_TO_25 -> ruleId.startsWith("JDK-");
        };
    }

    public static ScanProfile fromId(String id) {
        if (id == null) {
            throw new IllegalArgumentException("profile must not be null");
        }
        String normalized = id.trim().toLowerCase(Locale.ROOT);
        for (ScanProfile profile : values()) {
            if (profile.id.equals(normalized)) {
                return profile;
            }
        }
        throw new IllegalArgumentException("Unknown profile '" + id + "' (expected one of " + String.join(", ", ids()) + ")");
    }

    public static List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (ScanProfile profile : values()) {
            ids.add(profile.id);
        }
        return List.copyOf(ids);
    }
}
