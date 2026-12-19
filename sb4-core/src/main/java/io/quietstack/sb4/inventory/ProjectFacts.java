package io.quietstack.sb4.inventory;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Repository-level facts that rules need beyond a single file: declared dependencies, Boot parent,
 * compiler {@code -parameters} flag, virtual-thread and HikariCP settings.
 */
public final class ProjectFacts {
    private final List<PomModel> poms;
    private final Map<String, PomModel> pomsByPath;
    private final Set<String> dependencyCoordinates;
    private final List<ConfigEntry> configEntries;
    private final Map<String, List<ConfigEntry>> configByFile;
    private final String bootParentVersion;
    private final boolean compilerParametersEnabled;
    private final boolean virtualThreadsEnabled;
    private final Integer hikariMaximumPoolSize;
    private final boolean hikariAllowPoolSuspension;
    private final boolean usesJdbc;
    private final boolean usesJackson;
    private final String javaRelease;
    private final int javaFileCount;
    private final int totalLines;
    private final String configFileForProjectFindings;

    public ProjectFacts(List<PomModel> poms, List<ConfigEntry> configEntries, Set<String> javaImports,
                        int javaFileCount, int totalLines, String configFileForProjectFindings) {
        this.poms = List.copyOf(poms);
        Map<String, PomModel> byPath = new LinkedHashMap<>();
        Set<String> coordinates = new LinkedHashSet<>();
        for (PomModel pom : this.poms) {
            byPath.put(pom.path(), pom);
            for (PomModel.Dependency dependency : pom.dependencies()) {
                coordinates.add(dependency.coordinates());
            }
        }
        this.pomsByPath = Map.copyOf(byPath);
        this.dependencyCoordinates = Set.copyOf(coordinates);
        this.configEntries = List.copyOf(configEntries);
        Map<String, List<ConfigEntry>> byFile = new LinkedHashMap<>();
        for (ConfigEntry entry : this.configEntries) {
            byFile.computeIfAbsent(entry.file(), k -> new java.util.ArrayList<>()).add(entry);
        }
        Map<String, List<ConfigEntry>> frozen = new LinkedHashMap<>();
        for (Map.Entry<String, List<ConfigEntry>> e : byFile.entrySet()) {
            frozen.put(e.getKey(), List.copyOf(e.getValue()));
        }
        this.configByFile = Map.copyOf(frozen);

        String parentVersion = null;
        boolean parameters = false;
        String release = null;
        for (PomModel pom : this.poms) {
            if (pom.parent() != null && "spring-boot-starter-parent".equals(pom.parent().artifactId()) && parentVersion == null) {
                parentVersion = resolve(pom, pom.parent().version());
            }
            String property = pom.properties().get("maven.compiler.parameters");
            if (property != null && property.trim().equalsIgnoreCase("true")) {
                parameters = true;
            }
            for (PomModel.Plugin plugin : pom.plugins()) {
                if ("maven-compiler-plugin".equals(plugin.artifactId())) {
                    if ("true".equalsIgnoreCase(plugin.configuration().get("parameters"))) {
                        parameters = true;
                    }
                    if (release == null) {
                        release = firstNonEmpty(plugin.configuration().get("release"), null);
                    }
                }
            }
            if (release == null) {
                release = firstNonEmpty(pom.properties().get("maven.compiler.release"), pom.properties().get("java.version"));
            }
        }
        this.bootParentVersion = parentVersion;
        this.compilerParametersEnabled = parameters || parentVersion != null;
        this.javaRelease = release == null ? "unknown" : release;

        boolean virtual = false;
        Integer maxPool = null;
        boolean suspension = false;
        for (ConfigEntry entry : this.configEntries) {
            if (entry.key().equals("spring.threads.virtual.enabled") && entry.isTrue()) {
                virtual = true;
            } else if (entry.key().equals("spring.datasource.hikari.maximum-pool-size") && maxPool == null) {
                maxPool = entry.asInt();
            } else if (entry.key().equals("spring.datasource.hikari.allow-pool-suspension") && entry.isTrue()) {
                suspension = true;
            }
        }
        this.virtualThreadsEnabled = virtual;
        this.hikariMaximumPoolSize = maxPool;
        this.hikariAllowPoolSuspension = suspension;

        boolean jdbc = false;
        boolean jackson = false;
        for (String coordinates2 : this.dependencyCoordinates) {
            String artifact = coordinates2.substring(coordinates2.indexOf(':') + 1);
            if (artifact.contains("jdbc") || artifact.contains("data-jpa") || artifact.contains("HikariCP")
                    || artifact.contains("mybatis") || artifact.equals("spring-boot-starter-data-jpa")) {
                jdbc = true;
            }
            if (artifact.toLowerCase(java.util.Locale.ROOT).contains("jackson")) {
                jackson = true;
            }
        }
        for (String imported : javaImports) {
            if (imported.startsWith("com.fasterxml.jackson.") || imported.startsWith("tools.jackson.")) {
                jackson = true;
            }
            if (imported.startsWith("javax.sql.") || imported.startsWith("java.sql.") || imported.startsWith("org.springframework.jdbc")
                    || imported.startsWith("org.springframework.data.jpa") || imported.startsWith("jakarta.persistence")) {
                jdbc = true;
            }
        }
        this.usesJdbc = jdbc;
        this.usesJackson = jackson;
        this.javaFileCount = javaFileCount;
        this.totalLines = totalLines;
        this.configFileForProjectFindings = configFileForProjectFindings;
    }

    private static String firstNonEmpty(String preferred, String fallback) {
        if (preferred != null && !preferred.isBlank()) {
            return preferred.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return null;
    }

    private static String resolve(PomModel pom, String version) {
        if (version == null) {
            return "";
        }
        String trimmed = version.trim();
        if (trimmed.matches("\\$\\{[A-Za-z0-9_.-]+}")) {
            String key = trimmed.substring(2, trimmed.length() - 1);
            return pom.properties().getOrDefault(key, trimmed);
        }
        return trimmed;
    }

    public List<PomModel> poms() {
        return poms;
    }

    public PomModel pom(String relativePath) {
        return pomsByPath.get(relativePath);
    }

    public boolean hasDependency(String groupId, String artifactId) {
        return dependencyCoordinates.contains(groupId + ":" + artifactId);
    }

    public boolean hasArtifact(String artifactId) {
        for (String coordinates : dependencyCoordinates) {
            if (coordinates.endsWith(":" + artifactId)) {
                return true;
            }
        }
        return false;
    }

    public Set<String> dependencyCoordinates() {
        return dependencyCoordinates;
    }

    public List<ConfigEntry> configEntries() {
        return configEntries;
    }

    public List<ConfigEntry> configEntriesFor(String relativePath) {
        return configByFile.getOrDefault(relativePath, List.of());
    }

    public Optional<ConfigEntry> configEntry(String key) {
        for (ConfigEntry entry : configEntries) {
            if (entry.key().equals(key)) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    public String bootParentVersion() {
        return bootParentVersion;
    }

    public boolean hasBootParent() {
        return bootParentVersion != null;
    }

    public boolean compilerParametersEnabled() {
        return compilerParametersEnabled;
    }

    public boolean virtualThreadsEnabled() {
        return virtualThreadsEnabled;
    }

    /** Configured HikariCP maximum pool size, or null when the default (10) applies. */
    public Integer hikariMaximumPoolSize() {
        return hikariMaximumPoolSize;
    }

    public boolean hikariAllowPoolSuspension() {
        return hikariAllowPoolSuspension;
    }

    public boolean usesJdbc() {
        return usesJdbc;
    }

    public boolean usesJackson() {
        return usesJackson;
    }

    public String javaRelease() {
        return javaRelease;
    }

    public int moduleCount() {
        return Math.max(1, poms.size());
    }

    public int javaFileCount() {
        return javaFileCount;
    }

    public int totalLines() {
        return totalLines;
    }

    public String configFileForProjectFindings() {
        return configFileForProjectFindings;
    }
}
