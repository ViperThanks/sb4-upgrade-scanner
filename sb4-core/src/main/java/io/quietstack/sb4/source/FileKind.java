package io.quietstack.sb4.source;

/** Kinds of files the scanner understands. Everything else is loaded but never scanned. */
public enum FileKind {
    JAVA,
    POM,
    /**
     * Gradle build files: {@code build.gradle}, {@code build.gradle.kts}, {@code settings.gradle}, {@code settings.gradle.kts},
     * {@code gradle/libs.versions.toml} and {@code gradle/wrapper/gradle-wrapper.properties}. Dependency, starter,
     * toolchain and JVM-flag rules read them like a POM, with exact line numbers.
     */
    GRADLE_BUILD,
    YAML,
    PROPERTIES,
    /** {@code META-INF/spring.factories}: the auto-configuration registration Boot 3 stopped reading. */
    SPRING_FACTORIES,
    /** {@code Dockerfile}, {@code Dockerfile.*}, {@code *.dockerfile}: base image and JVM launch flags. */
    DOCKERFILE,
    /** {@code *.sh}, {@code jvm.options}, {@code Procfile}: launch scripts that carry JVM options. */
    SCRIPT,
    OTHER;

    public boolean isConfig() {
        return this == YAML || this == PROPERTIES;
    }

    /** Files that may carry JVM options: Dockerfiles, launch scripts and Kubernetes-style manifests. */
    public boolean isJvmLaunch() {
        return this == DOCKERFILE || this == SCRIPT || this == YAML;
    }
}
