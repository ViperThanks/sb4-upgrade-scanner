package io.quietstack.sb4.inventory;

import java.util.List;
import java.util.Map;

/**
 * Parsed {@code pom.xml}. Only the parts the rules need are modelled; placeholders are resolved against the
 * POM's own {@code <properties>} and {@code project.version} when possible.
 *
 * @param path            path relative to the scan root
 * @param parent          parent coordinates, or null
 * @param packaging       packaging, default {@code jar}
 * @param properties      effective properties (raw values)
 * @param dependencies    dependencies declared at project level and inside profiles
 * @param plugins         build plugins with their flat configuration (including pluginManagement entries distinguished by BuildPlugin.managed)
 * @param modules         module names
 */
public record PomModel(
        String path,
        ParentPom parent,
        String packaging,
        Map<String, String> properties,
        List<Dependency> dependencies,
        List<BuildPlugin> plugins,
        List<String> modules) implements BuildModel {

    public PomModel {
        properties = Map.copyOf(properties);
        dependencies = List.copyOf(dependencies);
        plugins = List.copyOf(plugins);
        modules = List.copyOf(modules);
    }

    public record ParentPom(String groupId, String artifactId, String version, int line) {
        public String coordinates() {
            return groupId + ":" + artifactId;
        }
    }
}
