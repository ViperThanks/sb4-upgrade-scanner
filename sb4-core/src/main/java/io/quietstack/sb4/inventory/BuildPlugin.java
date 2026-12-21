package io.quietstack.sb4.inventory;

import java.util.Map;

/**
 * One build plugin declaration: a Maven {@code <plugin>} or a Gradle {@code plugins { id(...) version ... }} /
 * {@code alias(libs.plugins....)} block.
 *
 * @param groupId       Maven plugin groupId (the default {@code org.apache.maven.plugins} is filled in); empty for Gradle
 * @param artifactId    Maven plugin artifactId or the Gradle plugin id ({@code org.springframework.boot})
 * @param version       literal version, a placeholder, or null when inherited / managed
 * @param configuration flat Maven plugin configuration; for Gradle the {@code apply} flag ({@code "false"} when
 *                      the plugin is declared for subprojects only)
 * @param line          1-based line of the declaration
 * @param managed       true when declared under {@code <pluginManagement>} (manages the version only, not executed directly)
 */
public record BuildPlugin(String groupId, String artifactId, String version, Map<String, String> configuration, int line, boolean managed) {

    public BuildPlugin {
        configuration = Map.copyOf(configuration);
    }

    /** Compatibility constructor for Gradle and existing callers: not a pluginManagement entry. */
    public BuildPlugin(String groupId, String artifactId, String version, Map<String, String> configuration, int line) {
        this(groupId, artifactId, version, configuration, line, false);
    }

    public String coordinates() {
        return groupId + ":" + artifactId;
    }

    /** Gradle: {@code apply false} means the plugin is only declared so that subprojects can apply it. */
    public boolean isApplyFalse() {
        return "false".equalsIgnoreCase(configuration.get("apply"));
    }
}
