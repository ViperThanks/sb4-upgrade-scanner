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

    /** 识别 @FeignClient / @HttpExchange 注解（排除注释与字符串后的完整代码视图）。 */
    private static final Pattern REMOTE_CLIENT_ANNOTATION = Pattern.compile("@\\s*(?:[\\w$]+\\s*\\.\\s*)*(?:FeignClient|HttpExchange)\\b");
    /** Java 接口声明，用于把注解落到接口简单名。 */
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
     * 从单个 Java 文件提取标注 @FeignClient 或 @HttpExchange 的接口简单名。
     * 注解可能写在接口声明前，也可能写在接口方法的 @HttpExchange 上（此时归到其所在/最近的接口）。
     */
    static Set<String> remoteClientInterfaces(SourceFile file) {
        String code = String.join("\n", file.codeLines());
        Matcher annotation = REMOTE_CLIENT_ANNOTATION.matcher(code);
        if (!annotation.find()) {
            return Set.of();
        }
        List<int[]> ranges = new ArrayList<>();
        List<String> names = new ArrayList<>();
        Matcher declaration = INTERFACE_DECLARATION.matcher(code);
        while (declaration.find()) {
            ranges.add(new int[] {declaration.start(), declaration.end()});
            names.add(declaration.group(1));
        }
        if (names.isEmpty()) {
            return Set.of();
        }
        Set<String> found = new LinkedHashSet<>();
        do {
            int position = annotation.start();
            int chosen = -1;
            // 若注解之前已有接口声明（方法级 @HttpExchange 或接口内注解），归到最近的接口；否则（类级注解）
            // 取其后第一个接口声明。
            for (int i = 0; i < ranges.size(); i++) {
                if (ranges.get(i)[0] < position) {
                    chosen = i;
                }
            }
            if (chosen < 0) {
                for (int i = 0; i < ranges.size(); i++) {
                    if (ranges.get(i)[0] > position) {
                        chosen = i;
                        break;
                    }
                }
            }
            if (chosen >= 0) {
                found.add(names.get(chosen));
            }
        } while (annotation.find());
        return found;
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
