package io.quietstack.sb4.inventory;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.source.FileKind;
import io.quietstack.sb4.source.ProjectScan;
import io.quietstack.sb4.source.PropertiesParser;
import io.quietstack.sb4.source.SourceFile;
import io.quietstack.sb4.source.YamlFlattener;

/** Builds {@link ProjectFacts} from a loaded {@link ProjectScan}. */
public final class InventoryBuilder {
    private InventoryBuilder() {
    }

    /** Matches {@code @FeignClient} / {@code @HttpExchange} in the comment- and literal-free code view. */
    private static final Pattern REMOTE_CLIENT_ANNOTATION = Pattern.compile("@\\s*(?:[\\w$]+\\s*\\.\\s*)*(?:FeignClient|HttpExchange)\\b");
    /** Matches a Java interface declaration so an annotation can be resolved to its interface simple name. */
    private static final Pattern INTERFACE_DECLARATION = Pattern.compile("\\binterface\\s+([A-Za-z_$][\\w$]*)");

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
        Set<String> imports = new LinkedHashSet<>();
        Set<String> remoteInterfaces = new LinkedHashSet<>();
        int javaFiles = 0;
        int totalLines = 0;
        for (SourceFile file : project.files()) {
            totalLines += file.lines().size();
            if (file.kind() == FileKind.JAVA) {
                javaFiles++;
                imports.addAll(file.imports());
                remoteInterfaces.addAll(remoteClientInterfaces(file));
            }
        }
        String configFile = project.files().stream()
                // project-level property findings anchor on a Spring Boot config file (application*.yml / .properties), never on a
                // workflow, compose or manifest YAML that merely happens to sort first
                .filter(f -> f.kind().isConfig() && isSpringConfigFile(f.relativePath()))
                .map(SourceFile::relativePath)
                .findFirst()
                .or(() -> project.files().stream().filter(f -> f.kind().isConfig()).map(SourceFile::relativePath).findFirst())
                .orElse(project.files(FileKind.POM).isEmpty() ? firstBuildScript(project) : project.files(FileKind.POM).get(0).relativePath());
        return new ProjectFacts(poms, gradle, entries, imports, remoteInterfaces, javaFiles, totalLines, configFile);
    }

    /**
     * Extracts the simple names of interfaces annotated with {@code @FeignClient} or {@code @HttpExchange}
     * from one Java file. A class-level annotation belongs to the interface declared right after it, while a
     * method-level {@code @HttpExchange} belongs to the interface whose body contains it (brace-depth check),
     * so an unannotated API contract declared first in the same file never steals the annotation.
     */
    static Set<String> remoteClientInterfaces(SourceFile file) {
        String code = String.join("\n", file.codeLines());
        Matcher annotation = REMOTE_CLIENT_ANNOTATION.matcher(code);
        if (!annotation.find()) {
            return Set.of();
        }
        List<InterfaceRange> ranges = new ArrayList<>();
        Matcher declaration = INTERFACE_DECLARATION.matcher(code);
        while (declaration.find()) {
            int open = code.indexOf('{', declaration.end());
            int close = open >= 0 ? matchingBrace(code, open) : -1;
            ranges.add(new InterfaceRange(declaration.group(1), declaration.start(), open, close));
        }
        if (ranges.isEmpty()) {
            return Set.of();
        }
        Set<String> found = new LinkedHashSet<>();
        do {
            int position = annotation.start();
            int chosen = -1;
            // 先按花括号真实边界判断注解是否在某个 interface 体内（方法级 @HttpExchange）；
            // 不在任何体内时只可能是类级注解，必须归给它之后最近的 interface 声明（不能归给前面的普通接口）。
            for (int i = 0; i < ranges.size(); i++) {
                if (ranges.get(i).contains(position)) {
                    chosen = i;
                    break;
                }
            }
            if (chosen < 0) {
                for (int i = 0; i < ranges.size(); i++) {
                    if (ranges.get(i).start() > position) {
                        chosen = i;
                        break;
                    }
                }
            }
            if (chosen >= 0) {
                found.add(ranges.get(chosen).name());
            }
        } while (annotation.find());
        return found;
    }

    /** Character offset with the brace pair of one interface body, used to tell class-level from method-level annotations. */
    private record InterfaceRange(String name, int start, int bodyOpen, int bodyClose) {
        boolean contains(int position) {
            return bodyOpen >= 0 && bodyClose >= 0 && position > bodyOpen && position < bodyClose;
        }
    }

    /** Finds the matching closing brace for {@code open}; the code view has comments and literals blanked out. */
    private static int matchingBrace(String code, int open) {
        int depth = 0;
        for (int i = open; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** {@code application*.yml|yaml|properties} and {@code bootstrap*} counterparts, the files Spring Boot actually reads. */
    static boolean isSpringConfigFile(String relativePath) {
        String name = relativePath.substring(relativePath.lastIndexOf('/') + 1).toLowerCase(java.util.Locale.ROOT);
        int dot = name.lastIndexOf('.');
        if (dot < 0) {
            return false;
        }
        String extension = name.substring(dot + 1);
        String stem = name.substring(0, dot);
        boolean configExtension = extension.equals("yml") || extension.equals("yaml") || extension.equals("properties");
        return configExtension && (stem.equals("application") || stem.startsWith("application-") || stem.equals("bootstrap")
                || stem.startsWith("bootstrap-"));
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
