package io.quietstack.sb4.inventory;

/**
 * One dependency declared in a build file ({@code pom.xml}, {@code build.gradle}, {@code build.gradle.kts},
 * {@code libs.versions.toml}); the rules that inspect dependencies are build-tool agnostic.
 *
 * @param groupId    groupId ({@code org.springframework.boot}); empty when the notation carries none
 * @param artifactId artifactId ({@code spring-boot-starter-web}); for Gradle a bare {@code g:a} notation
 * @param version    literal version, a placeholder ({@code ${lombok.version}}, {@code $lombok}) or null when the
 *                   version is managed by the parent / BOM / plugin
 * @param scope      Maven scope or Gradle configuration name ({@code test}, {@code implementation},
 *                   {@code testImplementation}); null when unknown
 * @param line       1-based line of the declaration
 * @param inProfile  true when declared inside a Maven profile
 */
public record Dependency(String groupId, String artifactId, String version, String scope, int line, boolean inProfile) {

    public String coordinates() {
        return groupId + ":" + artifactId;
    }

    public boolean isTestScope() {
        return "test".equals(scope) || scope != null && scope.toLowerCase(java.util.Locale.ROOT).startsWith("test");
    }
}
