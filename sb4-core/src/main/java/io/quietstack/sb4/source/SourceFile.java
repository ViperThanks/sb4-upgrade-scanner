package io.quietstack.sb4.source;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A loaded source file. Java files get a second, comment- and string-free view ({@link #codeLines()})
 * so that rules never match on prose or literals; config files keep raw lines because they are parsed structurally.
 */
public final class SourceFile {
    private static final Pattern IMPORT = Pattern.compile("^\\s*import\\s+(?:static\\s+)?([\\w.$]+(?:\\.\\*)?)\\s*;");

    private final Path root;
    private final String relativePath;
    private final FileKind kind;
    private final List<String> lines;
    private final List<String> codeLines;
    private final Set<String> imports;

    private SourceFile(Path root, String relativePath, FileKind kind, List<String> lines) {
        this.root = root;
        this.relativePath = relativePath;
        this.kind = kind;
        this.lines = List.copyOf(lines);
        this.codeLines = kind == FileKind.JAVA ? JavaText.strip(lines) : this.lines;
        Set<String> collected = new LinkedHashSet<>();
        for (String code : codeLines) {
            Matcher matcher = IMPORT.matcher(code);
            if (matcher.find()) {
                collected.add(matcher.group(1));
            }
        }
        this.imports = Set.copyOf(collected);
    }

    public static SourceFile load(Path root, Path file) throws IOException {
        String text = TextFiles.decode(Files.readAllBytes(file));
        return of(root, root.relativize(file).toString().replace(file.getFileSystem().getSeparator(), "/"), text);
    }

    public static SourceFile of(Path root, String relativePath, String text) {
        // UTF-8 byte-order mark(s) kept by the decoder (editors can stack two): they would glue themselves to the first key / tag
        while (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }
        List<String> lines = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                lines.add(stripCr(text, start, i));
                start = i + 1;
            } else if (c == '\r') {
                lines.add(text.substring(start, i));
                if (i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                start = i + 1;
            }
        }
        if (start < text.length() || lines.isEmpty()) {
            lines.add(stripCr(text, start, text.length()));
        }
        return new SourceFile(root, relativePath, kindOf(relativePath), lines);
    }

    private static String stripCr(String text, int start, int end) {
        if (end > start && text.charAt(end - 1) == '\r') {
            return text.substring(start, end - 1);
        }
        return text.substring(start, end);
    }

    public static FileKind kindOf(String relativePath) {
        String lower = relativePath.toLowerCase(Locale.ROOT);
        String name = lower.substring(lower.lastIndexOf('/') + 1);
        if (name.endsWith(".java")) {
            return FileKind.JAVA;
        }
        if (name.equals("pom.xml")) {
            return FileKind.POM;
        }
        if (isGradleBuildFile(name, lower)) {
            return FileKind.GRADLE_BUILD;
        }
        if (name.endsWith(".yml") || name.endsWith(".yaml")) {
            return FileKind.YAML;
        }
        if (name.endsWith(".properties")) {
            return FileKind.PROPERTIES;
        }
        if (lower.endsWith("meta-inf/spring.factories")) {
            return FileKind.SPRING_FACTORIES;
        }
        if (name.equals("dockerfile") || name.startsWith("dockerfile.") && !name.endsWith(".md") && !name.endsWith(".txt")
                || name.endsWith(".dockerfile")) {
            return FileKind.DOCKERFILE;
        }
        if (name.endsWith(".sh") || name.equals("jvm.options") || name.equals("procfile")) {
            return FileKind.SCRIPT;
        }
        return FileKind.OTHER;
    }

    static boolean isGradleBuildFile(String name, String lowerPath) {
        return name.equals("build.gradle") || name.equals("build.gradle.kts") || name.equals("settings.gradle")
                || name.equals("settings.gradle.kts") || lowerPath.equals("gradle/libs.versions.toml")
                || lowerPath.endsWith("/gradle/libs.versions.toml") || lowerPath.endsWith("gradle/wrapper/gradle-wrapper.properties");
    }

    /** Groovy or Kotlin build script ({@code *.gradle}, {@code *.gradle.kts}), as opposed to catalog and wrapper files. */
    public boolean isGradleScript() {
        return kind == FileKind.GRADLE_BUILD && (relativePath.endsWith(".gradle") || relativePath.endsWith(".gradle.kts"));
    }

    public Path root() {
        return root;
    }

    /** Path relative to the scan root with forward slashes; never absolute, so reports never leak local paths. */
    public String relativePath() {
        return relativePath;
    }

    public Path path() {
        return root.resolve(relativePath);
    }

    public FileKind kind() {
        return kind;
    }

    public List<String> lines() {
        return lines;
    }

    /** Comment- and literal-free view for Java; identical to {@link #lines()} for other kinds. */
    public List<String> codeLines() {
        return codeLines;
    }

    /** Fully qualified imports (including static imports and wildcard imports). */
    public Set<String> imports() {
        return imports;
    }

    public boolean isTest() {
        return relativePath.contains("src/test/") || relativePath.startsWith("src/test/");
    }

    public boolean importsPrefix(String prefix) {
        for (String imported : imports) {
            if (imported.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    public String text() {
        return String.join("\n", lines);
    }

    @Override
    public String toString() {
        return relativePath + " (" + kind + ", " + lines.size() + " lines)";
    }
}
