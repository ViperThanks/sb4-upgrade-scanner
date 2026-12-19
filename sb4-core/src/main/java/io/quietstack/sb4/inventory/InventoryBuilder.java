package io.quietstack.sb4.inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import io.quietstack.sb4.source.FileKind;
import io.quietstack.sb4.source.ProjectScan;
import io.quietstack.sb4.source.PropertiesParser;
import io.quietstack.sb4.source.SourceFile;
import io.quietstack.sb4.source.YamlFlattener;

/** Builds {@link ProjectFacts} from a loaded {@link ProjectScan}. */
public final class InventoryBuilder {
    private InventoryBuilder() {
    }

    public static ProjectFacts build(ProjectScan project) {
        List<PomModel> poms = new ArrayList<>();
        for (SourceFile pom : project.files(FileKind.POM)) {
            poms.add(PomParser.parse(pom.relativePath(), pom.text()));
        }
        List<GradleModel> gradle = new ArrayList<>();
        List<SourceFile> gradleFiles = project.files(FileKind.GRADLE_BUILD);
        // The version catalog is read first so that libs.* aliases in the build scripts resolve.
        VersionCatalog catalog = VersionCatalog.EMPTY;
        for (SourceFile file : gradleFiles) {
            if (file.relativePath().endsWith(".toml")) {
                catalog = VersionCatalog.parse(file.relativePath(), file.lines());
                break;
            }
        }
        for (SourceFile file : gradleFiles) {
            gradle.add(GradleParser.parse(file, catalog));
        }
        List<ConfigEntry> entries = new ArrayList<>();
        for (SourceFile yaml : project.files(FileKind.YAML)) {
            for (YamlFlattener.Entry entry : YamlFlattener.flatten(yaml.lines())) {
                entries.add(new ConfigEntry(yaml.relativePath(), entry.key(), entry.value(), entry.line()));
            }
        }
        for (SourceFile properties : project.files(FileKind.PROPERTIES)) {
            for (PropertiesParser.Entry entry : PropertiesParser.parse(properties.lines())) {
                entries.add(new ConfigEntry(properties.relativePath(), entry.key(), entry.value(), entry.line()));
            }
        }
        Set<String> imports = new java.util.LinkedHashSet<>();
        int javaFiles = 0;
        int totalLines = 0;
        for (SourceFile file : project.files()) {
            totalLines += file.lines().size();
            if (file.kind() == FileKind.JAVA) {
                javaFiles++;
                imports.addAll(file.imports());
            }
        }
        String configFile = project.files().stream()
                .filter(f -> f.kind().isConfig())
                .map(SourceFile::relativePath)
                .findFirst()
                .orElse(project.files(FileKind.POM).isEmpty() ? firstBuildScript(project) : project.files(FileKind.POM).get(0).relativePath());
        return new ProjectFacts(poms, gradle, entries, imports, javaFiles, totalLines, configFile);
    }

    private static String firstBuildScript(ProjectScan project) {
        for (SourceFile file : project.files(FileKind.GRADLE_BUILD)) {
            if (file.isGradleScript()) {
                return file.relativePath();
            }
        }
        return null;
    }
}
