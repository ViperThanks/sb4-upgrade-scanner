package io.quietstack.sb4.inventory;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parsed Gradle build file ({@code build.gradle}, {@code build.gradle.kts}, {@code settings.gradle(.kts)},
 * {@code gradle/libs.versions.toml}, {@code gradle/wrapper/gradle-wrapper.properties}): plugins, dependencies
 * (string, map and version-catalog notation), placeholder properties and toolchain pins, all with line numbers.
 *
 * @param path           path relative to the scan root
 * @param plugins        {@code plugins { id(...) version ... }} / {@code alias(libs.plugins....)} declarations
 * @param dependencies   declared dependencies in configuration order
 * @param properties     {@code val}/{@code def}/{@code ext} string values plus the catalog's {@code [versions]}
 * @param toolchainPins  {@code sourceCompatibility}/{@code targetCompatibility}, {@code release}/toolchain and
 *                       wrapper distribution pins
 * @param parametersLine line that enables the {@code -parameters} compiler flag, {@code 0} when absent
 */
public record GradleModel(
        String path,
        List<BuildPlugin> plugins,
        List<Dependency> dependencies,
        Map<String, String> properties,
        List<ToolchainPin> toolchainPins,
        int parametersLine) implements BuildModel {

    public static final String SPRING_BOOT_PLUGIN = "org.springframework.boot";

    public GradleModel {
        plugins = List.copyOf(plugins);
        dependencies = List.copyOf(dependencies);
        properties = Map.copyOf(properties);
        toolchainPins = List.copyOf(toolchainPins);
    }

    public enum PinKind {
        /** {@code sourceCompatibility = '1.8'} / {@code targetCompatibility}: no {@code --release} guard. */
        SOURCE_TARGET,
        /** {@code options.release = 17} / {@code languageVersion = JavaLanguageVersion.of(17)} / {@code jvmToolchain(17)}. */
        RELEASE,
        /** {@code distributionUrl} of {@code gradle-wrapper.properties}: the Gradle version that runs the build. */
        GRADLE_WRAPPER
    }

    /**
     * @param name  the property or expression as written ({@code sourceCompatibility}, {@code release},
     *              {@code languageVersion}, {@code distributionUrl})
     * @param value raw right-hand side ({@code JavaVersion.VERSION_1_8}, {@code 17}, {@code 8.5})
     */
    public record ToolchainPin(PinKind kind, String name, String value, int line) {
    }

    /** The Spring Boot plugin declaration of this file, or null. */
    public BuildPlugin springBootPlugin() {
        for (BuildPlugin plugin : plugins) {
            if (SPRING_BOOT_PLUGIN.equals(plugin.artifactId())) {
                return plugin;
            }
        }
        return null;
    }

    /** True when the Spring Boot Gradle plugin is applied here ({@code apply false} and settings declarations do not count). */
    public boolean springBootPluginApplied() {
        BuildPlugin plugin = springBootPlugin();
        return plugin != null && !plugin.isApplyFalse();
    }

    /** Java release this file targets: {@code release} / toolchain first, then {@code sourceCompatibility}; null when unknown. */
    public String javaRelease() {
        for (ToolchainPin pin : toolchainPins) {
            if (pin.kind() == PinKind.RELEASE) {
                Integer major = GradleParser.majorOf(pin.value());
                return major == null ? null : String.valueOf(major);
            }
        }
        for (ToolchainPin pin : toolchainPins) {
            if (pin.kind() == PinKind.SOURCE_TARGET) {
                Integer major = GradleParser.majorOf(pin.value());
                return major == null ? null : String.valueOf(major);
            }
        }
        return null;
    }

    public boolean isSettings() {
        return path.endsWith("settings.gradle") || path.endsWith("settings.gradle.kts");
    }

    public boolean isCatalog() {
        return path.endsWith(".toml");
    }

    public boolean isWrapperProperties() {
        return path.endsWith("gradle-wrapper.properties");
    }

    /** Build scripts ({@code build.gradle(.kts)}), as opposed to settings, catalog and wrapper files. */
    public boolean isBuildScript() {
        return !isSettings() && !isCatalog() && !isWrapperProperties();
    }

    /** Major Gradle version of a wrapper distribution reference such as {@code 8.5} or {@code 7.6.4}, or null. */
    public String gradleWrapperVersion() {
        for (ToolchainPin pin : toolchainPins) {
            if (pin.kind() == PinKind.GRADLE_WRAPPER) {
                return pin.value();
            }
        }
        return null;
    }

    /**
     * Compares a Gradle distribution version such as {@code 8.14.3} with a {@code major.minor} release: negative when the
     * distribution is older, zero when equal, positive when newer. Components compare numerically (8.14 is newer than 8.5).
     */
    public static int compareGradleVersion(String version, int major, int minor) {
        String[] parts = version.split("\\.");
        int[] numbers = new int[2];
        for (int i = 0; i < 2; i++) {
            try {
                numbers[i] = i < parts.length ? Integer.parseInt(parts[i]) : 0;
            } catch (NumberFormatException e) {
                numbers[i] = 0;
            }
        }
        int majorDiff = Integer.compare(numbers[0], major);
        return majorDiff != 0 ? majorDiff : Integer.compare(numbers[1], minor);
    }
}
