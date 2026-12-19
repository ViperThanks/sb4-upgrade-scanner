package io.quietstack.sb4.inventory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.source.BuildScriptText;
import io.quietstack.sb4.source.SourceFile;

/**
 * Line-oriented reader for Gradle build files: Groovy and Kotlin DSL, string / map / version-catalog dependency
 * notations, {@code plugins} blocks, placeholder properties and toolchain pins. Works on a comment-free view
 * so commented-out dependencies never produce findings; every item keeps its 1-based line number.
 */
public final class GradleParser {
    private static final Pattern PLUGIN_ID_CALL = Pattern.compile("(?<![\\w.])id\\s*\\(\\s*([\"'])([\\w.-]+)\\1\\s*\\)");
    private static final Pattern PLUGIN_ID_BARE = Pattern.compile("(?<![\\w.])id\\s+([\"'])([\\w.-]+)\\1");
    private static final Pattern VERSION_AFTER = Pattern.compile("^\\s*,?\\s*version\\s*\\(?\\s*([\"'])([^\"']*)\\1\\s*\\)?");
    private static final Pattern APPLY_AFTER = Pattern.compile("^\\s*apply\\s*=?\\s*(true|false)");
    private static final Pattern APPLY_PLUGIN = Pattern.compile("apply\\s+plugin\\s*:\\s*([\"'])([\\w.-]+)\\1");
    private static final Pattern ALIAS_PLUGIN = Pattern.compile(
            "(?<![\\w.])alias\\s*\\(\\s*libs\\.plugins\\.([\\w.-]+)\\s*\\)(?:\\s*version\\s*\\(?\\s*([\"'])([^\"']*)\\2\\s*\\)?)?(?:\\s*apply\\s*=?\\s*(true|false))?");
    private static final Pattern BOOT_CLASSPATH = Pattern.compile("org\\.springframework\\.boot:spring-boot-gradle-plugin:([^\"'\\s]+)");
    private static final Pattern ALIAS_CALL = Pattern.compile("^\\s*([A-Za-z_]\\w*)\\s*\\(\\s*libs\\.((?!plugins\\.)[\\w.-]+)\\s*\\)");
    private static final Pattern ALIAS_BARE = Pattern.compile("^\\s*([A-Za-z_]\\w*)\\s+libs\\.((?!plugins\\.)[\\w.-]+)\\s*$");
    private static final Pattern CALL = Pattern.compile("^\\s*([A-Za-z_]\\w*)\\s*(\\(?)(.*)$");
    private static final Pattern STRING_LITERAL = Pattern.compile("([\"'])([^\"']+)\\1");
    /** {@code g:a}, {@code g:a:v}, {@code g:a:v:classifier@ext}; the version stops at the classifier or extension. */
    private static final Pattern COORDINATES = Pattern.compile("^([A-Za-z0-9_.\\-]+):([A-Za-z0-9_.\\-]+)(?::([^:@]+))?(?::[^@]*)?(?:@[\\w.]+)?$");
    private static final Pattern MAP_GROUP = Pattern.compile("\\bgroup\\s*[:=]\\s*([\"'])([^\"']+)\\1");
    private static final Pattern MAP_NAME = Pattern.compile("\\bname\\s*[:=]\\s*([\"'])([^\"']+)\\1");
    private static final Pattern MAP_VERSION = Pattern.compile("\\bversion\\s*[:=]\\s*([\"'])([^\"']+)\\1");
    private static final Pattern MAP_CONFIG = Pattern.compile("([A-Za-z_]\\w*)\\s*\\(?\\s*$");

    private static final Pattern VAL = Pattern.compile("(?<![\\w.])(?:val|var)\\s+(\\w+)\\s*(?::\\s*[\\w<>?.(), ]+)?\\s*=\\s*([\"'])([^\"']*)\\2");
    private static final Pattern EXT_DOT = Pattern.compile("(?<![\\w.])(?:ext|extra|project\\.ext|rootProject\\.ext|project\\.extra)\\.(\\w+)\\s*=\\s*([\"'])([^\"']*)\\2");
    private static final Pattern EXT_BRACKET = Pattern.compile("(?<![\\w.])(?:ext|extra|project\\.ext|project\\.extra)\\s*\\[\\s*[\"'](\\w+)[\"']\\s*]\\s*=\\s*([\"'])([^\"']*)\\2");
    private static final Pattern DEF = Pattern.compile("(?<![\\w.])def\\s+(\\w+)\\s*=\\s*([\"'])([^\"']*)\\2");
    private static final Pattern PLAIN_ASSIGN = Pattern.compile("^\\s*(\\w+)\\s*=\\s*([\"'])([^\"']*)\\2\\s*$");

    private static final Pattern SOURCE_TARGET = Pattern.compile("(?<![\\w.])(sourceCompatibility|targetCompatibility)\\s*=\\s*(.+?)\\s*$");
    private static final Pattern RELEASE = Pattern.compile("(?<![\\w.])(?:options\\.)?release\\s*(?:=|\\.set\\()\\s*(\\d+)\\s*\\)?");
    private static final Pattern LANGUAGE_VERSION = Pattern.compile("languageVersion\\s*(?:=|\\.set\\()\\s*(?:JavaLanguageVersion\\.of\\(\\s*)?(\\d+)");
    private static final Pattern JVM_TOOLCHAIN = Pattern.compile("jvmToolchain\\s*\\(\\s*(\\d+)\\s*\\)");
    private static final Pattern GRADLE_DISTRIBUTION = Pattern.compile("gradle-(\\d+\\.\\d+(?:\\.\\d+)?)-(?:bin|all)\\.zip");
    private static final Pattern PARAMETERS = Pattern.compile("[\"']-parameters[\"']|\\bparameters\\s*=\\s*true|isParameters\\s*=\\s*true");
    private static final Pattern MAJOR = Pattern.compile("^1\\.(\\d+)$|^(\\d+)$");

    private GradleParser() {
    }

    /** Notations that wrap a coordinate but declare no dependency: buildscript classpath, BOM imports, platform constraints. */
    private static final Set<String> NON_DEPENDENCY_NOTATIONS = Set.of("classpath", "mavenBom", "platform", "enforcedPlatform", "alias", "id", "constraints");

    public static GradleModel parse(SourceFile file, VersionCatalog catalog) {
        VersionCatalog effective = catalog == null ? VersionCatalog.EMPTY : catalog;
        boolean script = file.isGradleScript();
        List<String> code = script
                ? BuildScriptText.gradle(file.lines())
                : BuildScriptText.toml(file.lines());
        Session session = new Session(file.relativePath(), effective, code, script);
        return session.run();
    }

    /** Major Java version of a Gradle expression such as {@code JavaVersion.VERSION_1_8}, {@code '1.8'}, {@code 17}, {@code JavaLanguageVersion.of(21)}. */
    static Integer majorOf(String expression) {
        if (expression == null) {
            return null;
        }
        String e = expression.trim();
        Matcher version1 = Pattern.compile("VERSION_1_(\\d+)").matcher(e);
        if (version1.find()) {
            return Integer.valueOf(version1.group(1));
        }
        Matcher version = Pattern.compile("VERSION_(\\d+)").matcher(e);
        if (version.find()) {
            return Integer.valueOf(version.group(1));
        }
        Matcher of = Pattern.compile("(?:of|toVersion)\\(\\s*[\"']?(\\d+)").matcher(e);
        if (of.find()) {
            return Integer.valueOf(of.group(1));
        }
        String unquoted = BuildScriptText.unquote(e);
        Matcher major = MAJOR.matcher(unquoted);
        if (major.matches()) {
            return Integer.valueOf(major.group(1) != null ? major.group(1) : major.group(2));
        }
        return null;
    }

    /** Splits {@code g:a:v} / {@code g:a:v:classifier@ext} into group, artifact and version (version may be null). */
    static String[] coordinates(String notation) {
        Matcher matcher = COORDINATES.matcher(notation);
        if (!matcher.matches()) {
            return null;
        }
        return new String[] {matcher.group(1), matcher.group(2), matcher.group(3)};
    }

    private static final class Session {
        private final String path;
        private final VersionCatalog catalog;
        private final List<String> code;
        private final boolean script;
        private final Map<String, String> properties = new LinkedHashMap<>();
        private final List<BuildPlugin> plugins = new ArrayList<>();
        private final List<Dependency> dependencies = new ArrayList<>();
        private final List<GradleModel.ToolchainPin> pins = new ArrayList<>();
        private int parametersLine;

        Session(String path, VersionCatalog catalog, List<String> code, boolean script) {
            this.path = path;
            this.catalog = catalog;
            this.code = code;
            this.script = script;
            properties.putAll(catalog.versions());
        }

        GradleModel run() {
            if (!script) {
                // catalog and wrapper files carry no dependencies or plugins; only the wrapper pins a Gradle version
                for (int i = 0; i < code.size(); i++) {
                    toolchain(code.get(i), i);
                }
                return new GradleModel(path, plugins, dependencies, properties, pins, parametersLine);
            }
            for (String line : code) {
                collectProperties(line);
            }
            for (int i = 0; i < code.size(); i++) {
                String line = code.get(i);
                pluginFromLine(line, i);
                dependencyFromLine(line, i);
                toolchain(line, i);
                if (parametersLine == 0 && PARAMETERS.matcher(line).find()) {
                    parametersLine = i + 1;
                }
            }
            if (bootPluginVersion() == null) {
                for (int i = 0; i < code.size(); i++) {
                    Matcher classpath = BOOT_CLASSPATH.matcher(code.get(i));
                    if (classpath.find()) {
                        // apply plugin + buildscript classpath: the classpath carries the version
                        String version = resolve(classpath.group(1));
                        boolean replaced = false;
                        for (int p = 0; p < plugins.size(); p++) {
                            if (GradleModel.SPRING_BOOT_PLUGIN.equals(plugins.get(p).artifactId()) && plugins.get(p).version() == null) {
                                plugins.set(p, new BuildPlugin("", GradleModel.SPRING_BOOT_PLUGIN, version, plugins.get(p).configuration(), plugins.get(p).line()));
                                replaced = true;
                            }
                        }
                        if (!replaced) {
                            plugins.add(new BuildPlugin("", GradleModel.SPRING_BOOT_PLUGIN, version, Map.of(), i + 1));
                        }
                        break;
                    }
                }
            }
            return new GradleModel(path, plugins, dependencies, properties, pins, parametersLine);
        }

        private String resolve(String version) {
            if (version == null) {
                return null;
            }
            Matcher matcher = BuildModel.PLACEHOLDER.matcher(version);
            if (!matcher.matches()) {
                return version;
            }
            String key = matcher.group(1).replaceFirst("^(rootProject|project)\\.", "");
            return properties.getOrDefault(key, version);
        }

        private String bootPluginVersion() {
            for (BuildPlugin plugin : plugins) {
                if (GradleModel.SPRING_BOOT_PLUGIN.equals(plugin.artifactId()) && plugin.version() != null) {
                    return plugin.version();
                }
            }
            return null;
        }

        private void pluginFromLine(String line, int index) {
            int lineNumber = index + 1;
            Matcher alias = ALIAS_PLUGIN.matcher(line);
            if (alias.find()) {
                VersionCatalog.PluginDeclaration declaration = catalog.plugin(alias.group(1));
                String version = alias.group(3) != null && !alias.group(3).isEmpty() ? alias.group(3)
                        : declaration == null ? null : declaration.version();
                String apply = alias.group(4);
                plugins.add(new BuildPlugin("", declaration == null ? "libs.plugins." + alias.group(1) : declaration.id(),
                        resolve(version), applyConfig(apply, false), lineNumber));
                return;
            }
            String id = null;
            int end = -1;
            Matcher call = PLUGIN_ID_CALL.matcher(line);
            if (call.find()) {
                id = call.group(2);
                end = call.end();
            } else {
                Matcher bare = PLUGIN_ID_BARE.matcher(line);
                if (bare.find()) {
                    id = bare.group(2);
                    end = bare.end();
                }
            }
            if (id != null) {
                String rest = line.substring(end);
                Matcher version = VERSION_AFTER.matcher(rest);
                String resolved = null;
                if (version.find()) {
                    resolved = resolve(version.group(2));
                    rest = rest.substring(version.end());
                }
                Matcher apply = APPLY_AFTER.matcher(rest);
                String applyFlag = apply.find() ? apply.group(1) : null;
                plugins.add(new BuildPlugin("", id, resolved, applyConfig(applyFlag, isSettings()), lineNumber));
                return;
            }
            Matcher applied = APPLY_PLUGIN.matcher(line);
            if (applied.find()) {
                plugins.add(new BuildPlugin("", applied.group(2), null, Map.of(), lineNumber));
            }
        }

        private boolean isSettings() {
            return path.endsWith("settings.gradle") || path.endsWith("settings.gradle.kts");
        }

        private static Map<String, String> applyConfig(String applyFlag, boolean settingsDeclaration) {
            if (applyFlag == null) {
                return settingsDeclaration ? Map.of("apply", "false") : Map.of();
            }
            return Map.of("apply", applyFlag);
        }

        private void collectProperties(String line) {
            for (Pattern pattern : List.of(VAL, EXT_DOT, EXT_BRACKET, DEF, PLAIN_ASSIGN)) {
                Matcher matcher = pattern.matcher(line);
                if (matcher.find()) {
                    String key = matcher.group(1);
                    String value = matcher.group(3);
                    properties.putIfAbsent(key, value);
                }
            }
        }

        private void dependencyFromLine(String line, int index) {
            Matcher call = ALIAS_CALL.matcher(line);
            boolean found = call.find();
            if (!found) {
                call = ALIAS_BARE.matcher(line);
                found = call.find();
            }
            if (found) {
                VersionCatalog.Library library = catalog.library(call.group(2));
                if (library != null) {
                    dependencies.add(new Dependency(library.groupId(), library.artifactId(), library.version(), call.group(1), index + 1, false));
                }
                return;
            }
            Matcher mapGroup = MAP_GROUP.matcher(line);
            if (mapGroup.find()) {
                Matcher mapName = MAP_NAME.matcher(line);
                if (mapName.find()) {
                    Matcher mapVersion = MAP_VERSION.matcher(line);
                    String config = configOf(line, mapGroup.start());
                    String version = mapVersion.find() ? resolve(mapVersion.group(2)) : null;
                    dependencies.add(new Dependency(mapGroup.group(2), mapName.group(2), version, config, index + 1, false));
                    return;
                }
            }
            call = CALL.matcher(line);
            if (!call.matches()) {
                return;
            }
            String config = call.group(1);
            String rest = call.group(3);
            String literal = firstLiteral(rest);
            int declarationLine = index + 1;
            if (literal == null && call.group(2).equals("(")) {
                // multi-line call: implementation(\n    "g:a:v"\n)
                for (int j = index + 1; j < code.size() && j <= index + 12; j++) {
                    String next = code.get(j);
                    if (next.isBlank()) {
                        break;
                    }
                    literal = firstLiteral(next);
                    if (literal != null) {
                        declarationLine = j + 1;
                        break;
                    }
                    if (next.contains(")")) {
                        break;
                    }
                }
            }
            if (literal == null || NON_DEPENDENCY_NOTATIONS.contains(config)) {
                return;
            }
            String[] parts = coordinates(literal);
            if (parts == null) {
                return;
            }
            dependencies.add(new Dependency(parts[0], parts[1], parts[2] == null ? null : resolve(parts[2]), config, declarationLine, false));
        }

        private static String configOf(String line, int before) {
            Matcher config = MAP_CONFIG.matcher(line.substring(0, before));
            String found = null;
            while (config.find()) {
                found = config.group(1);
            }
            return found;
        }

        private static String firstLiteral(String text) {
            Matcher literal = STRING_LITERAL.matcher(text);
            return literal.find() ? literal.group(2) : null;
        }

        private void toolchain(String line, int index) {
            Matcher distribution = GRADLE_DISTRIBUTION.matcher(line);
            if (distribution.find()) {
                pins.add(new GradleModel.ToolchainPin(GradleModel.PinKind.GRADLE_WRAPPER, "distributionUrl", distribution.group(1), index + 1));
            }
            Matcher sourceTarget = SOURCE_TARGET.matcher(line);
            if (sourceTarget.find()) {
                pins.add(new GradleModel.ToolchainPin(GradleModel.PinKind.SOURCE_TARGET, sourceTarget.group(1), sourceTarget.group(2), index + 1));
                return;
            }
            Matcher release = RELEASE.matcher(line);
            if (release.find()) {
                pins.add(new GradleModel.ToolchainPin(GradleModel.PinKind.RELEASE, "release", release.group(1), index + 1));
                return;
            }
            Matcher languageVersion = LANGUAGE_VERSION.matcher(line);
            if (languageVersion.find()) {
                pins.add(new GradleModel.ToolchainPin(GradleModel.PinKind.RELEASE, "languageVersion", languageVersion.group(1), index + 1));
                return;
            }
            Matcher toolchain = JVM_TOOLCHAIN.matcher(line);
            if (toolchain.find()) {
                pins.add(new GradleModel.ToolchainPin(GradleModel.PinKind.RELEASE, "jvmToolchain", toolchain.group(1), index + 1));
            }
        }
    }
}
