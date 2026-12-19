package io.quietstack.sb4.inventory;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The build-tool independent view of one build file ({@code pom.xml} or a Gradle file): the dependencies and
 * plugins it declares, the properties placeholders resolve against, and the Java release it targets.
 */
public interface BuildModel {
    Pattern PLACEHOLDER = Pattern.compile("\\$\\{?([A-Za-z0-9_.-]+)}?");

    String path();

    /** Effective properties / versions of the build file (raw values). */
    Map<String, String> properties();

    List<Dependency> dependencies();

    List<BuildPlugin> plugins();

    /** True for Gradle build files, false for Maven POMs. */
    default boolean isGradle() {
        return this instanceof GradleModel;
    }

    /**
     * Resolves a placeholder version ({@code ${lombok.version}}, {@code $lombok}, {@code ${project.lombok}})
     * against the file's own properties; inherited or undefined properties yield null.
     */
    default String resolvePlaceholder(String version) {
        if (version == null) {
            return null;
        }
        Matcher matcher = PLACEHOLDER.matcher(version);
        if (!matcher.matches()) {
            return version;
        }
        String key = matcher.group(1).replaceFirst("^(rootProject|project)\\.", "");
        String resolved = properties().get(key);
        return resolved == null || resolved.isBlank() ? null : resolved.trim();
    }
}
