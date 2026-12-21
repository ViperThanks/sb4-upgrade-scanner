package io.quietstack.sb4.inventory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Repository-level facts that rules need beyond a single file: declared dependencies (Maven and Gradle), Boot
 * parent / plugin version, compiler {@code -parameters} flag, virtual-thread and HikariCP settings, and the
 * interface names annotated with {@code @FeignClient}/{@code @HttpExchange} for SB4-036's 1-hop remote calls.
 */
public final class ProjectFacts {
    private final List<PomModel> poms;
    private final List<GradleModel> gradle;
    private final Map<String, BuildModel> buildFiles;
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
    /** Simple names of repository interfaces annotated with {@code @FeignClient} / {@code @HttpExchange}, used by SB4-036. */
    private final Set<String> remoteClientInterfaces;

    /** Maven-only project (convenience for tests and embedders). */
    public ProjectFacts(List<PomModel> poms, List<ConfigEntry> configEntries, Set<String> javaImports,
                        int javaFileCount, int totalLines, String configFileForProjectFindings) {
        this(poms, List.of(), configEntries, javaImports, javaFileCount, totalLines, configFileForProjectFindings);
    }

    public ProjectFacts(List<PomModel> poms, List<GradleModel> gradle, List<ConfigEntry> configEntries,
                        Set<String> javaImports, int javaFileCount, int totalLines, String configFileForProjectFindings) {
        this(poms, gradle, configEntries, javaImports, Set.of(), javaFileCount, totalLines, configFileForProjectFindings);
    }

    /** Full constructor carrying the @FeignClient/@HttpExchange interface names; the 7-argument overload uses an empty set for compatibility. */
    public ProjectFacts(List<PomModel> poms, List<GradleModel> gradle, List<ConfigEntry> configEntries,
                        Set<String> javaImports, Set<String> remoteClientInterfaces, int javaFileCount, int totalLines,
                        String configFileForProjectFindings) {
        this.poms = List.copyOf(poms);
        this.gradle = List.copyOf(gradle);
        Map<String, BuildModel> byPath = new LinkedHashMap<>();
        Map<String, PomModel> pomByPath = new LinkedHashMap<>();
        Set<String> coordinates = new LinkedHashSet<>();
        for (PomModel pom : this.poms) {
            byPath.put(pom.path(), pom);
            pomByPath.put(pom.path(), pom);
            for (Dependency dependency : pom.dependencies()) {
                coordinates.add(dependency.coordinates());
            }
        }
        for (GradleModel model : this.gradle) {
            byPath.put(model.path(), model);
            for (Dependency dependency : model.dependencies()) {
                coordinates.add(dependency.coordinates());
            }
        }
        this.buildFiles = Map.copyOf(byPath);
        this.pomsByPath = Map.copyOf(pomByPath);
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
            for (BuildPlugin plugin : pom.plugins()) {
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
        boolean bootPluginApplied = false;
        boolean mavenBootParent = parentVersion != null;
        for (GradleModel model : this.gradle) {
            if (parentVersion == null) {
                BuildPlugin boot = model.springBootPlugin();
                if (boot != null && boot.version() != null) {
                    parentVersion = boot.version();
                }
            }
            if (model.parametersLine() > 0) {
                parameters = true;
            }
            if (model.springBootPluginApplied()) {
                bootPluginApplied = true;
            }
            if (release == null) {
                release = model.javaRelease();
            }
        }
        this.bootParentVersion = parentVersion;
        // The Spring Boot Gradle plugin configures every JavaCompile task with -parameters.
        this.compilerParametersEnabled = parameters || mavenBootParent || bootPluginApplied;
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
        this.remoteClientInterfaces = Set.copyOf(remoteClientInterfaces);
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

    public List<GradleModel> gradle() {
        return gradle;
    }

    /** Every build file (POMs and Gradle files) in scan order. */
    public List<BuildModel> buildFiles() {
        return new ArrayList<>(buildFiles.values());
    }

    /** POM or Gradle model of a build file, or null when the path is not a recognised build file. */
    public BuildModel buildFile(String relativePath) {
        return buildFiles.get(relativePath);
    }

    public PomModel pom(String relativePath) {
        return pomsByPath.get(relativePath);
    }

    public GradleModel gradle(String relativePath) {
        BuildModel model = buildFiles.get(relativePath);
        return model instanceof GradleModel g ? g : null;
    }

    /** True when the repository has at least one Gradle build script. */
    public boolean usesGradle() {
        for (GradleModel model : gradle) {
            if (model.isBuildScript()) {
                return true;
            }
        }
        return false;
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

    /**
     * Spring Boot version the build inherits: the Maven parent, or for Gradle projects the version of the
     * {@code org.springframework.boot} plugin.
     */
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

    /** Maven modules plus Gradle build scripts (settings, catalog and wrapper files do not count). */
    public int moduleCount() {
        int modules = poms.size();
        for (GradleModel model : gradle) {
            if (model.isBuildScript()) {
                modules++;
            }
        }
        return Math.max(1, modules);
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

    /** Simple names of interfaces annotated with @FeignClient or @HttpExchange (for example InventoryClient). */
    public Set<String> remoteClientInterfaces() {
        return remoteClientInterfaces;
    }
}
