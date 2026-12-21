package io.quietstack.sb4.rules.jdk;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.source.ProjectScan;
import io.quietstack.sb4.source.SourceFile;
import io.quietstack.sb4.source.FileKind;
import io.quietstack.sb4.source.YamlFlattener;

/**
 * Shared helpers for the JDK 8 → 21/25 rules: JEP references, rule metadata, JVM-option parsing over
 * launch files (Dockerfiles, shell scripts, jvm.options, Procfile, manifests) and simple version maths.
 */
final class JdkRuleSupport {
    private JdkRuleSupport() {
    }

    static final String JEP_247 = "https://openjdk.org/jeps/247";
    static final String JEP_252 = "https://openjdk.org/jeps/252";
    static final String JEP_261 = "https://openjdk.org/jeps/261";
    static final String JEP_320 = "https://openjdk.org/jeps/320";
    static final String JEP_363 = "https://openjdk.org/jeps/363";
    static final String JEP_372 = "https://openjdk.org/jeps/372";
    static final String JEP_390 = "https://openjdk.org/jeps/390";
    static final String JEP_400 = "https://openjdk.org/jeps/400";
    static final String JEP_403 = "https://openjdk.org/jeps/403";
    static final String JEP_411 = "https://openjdk.org/jeps/411";
    static final String JEP_421 = "https://openjdk.org/jeps/421";
    static final String JEP_471 = "https://openjdk.org/jeps/471";
    static final String JEP_490 = "https://openjdk.org/jeps/490";
    static final String BOOT3_MIGRATION = "https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide";
    static final String JAVA_MAN_PAGE = "https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html";
    static final String URL_JAVADOC = "https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/net/URL.html";

    static final String RECIPE_BOOT3_UPGRADE = "org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_0";
    static final String RECIPE_JAKARTA_EE10 = "org.openrewrite.java.migrate.jakarta.JakartaEE10";
    static final String RECIPE_JAVA8_TO_21 = "org.openrewrite.java.migrate.Java8toJava21";
    static final String RECIPE_UPGRADE_JAVA21 = "org.openrewrite.java.migrate.UpgradeToJava21";
    static final String RECIPE_UPGRADE_DEPENDENCY = "org.openrewrite.maven.UpgradeDependencyVersion";
    static final String RECIPE_UPGRADE_PLUGIN = "org.openrewrite.maven.UpgradePluginVersion";

    private static final Pattern FLAG = Pattern.compile("-XX:([+-]?)(\\w+)(?:=(\\S*?))?(?=[\\s\"'`\\\\)]|$)");
    private static final Pattern ADD_OPENS = Pattern.compile("--add-opens\\s*=\\s*\\S+");
    private static final Pattern MAX_RAM_PERCENTAGE = Pattern.compile("-XX:MaxRAMPercentage=");
    private static final Pattern JDK_IMAGE = Pattern.compile("(?i)(jdk|jre|java|openjdk|temurin|corretto|zulu|liberica|sapmachine|ibmjava|graal|dragonwell)");
    private static final Pattern IMAGE_TAG_JDK = Pattern.compile(
            "(?i)(?:^|[-_])(?:jdk|jre|openjdk|temurin|corretto|zulu|liberica|sapmachine|dragonwell)[-_]?(?:1\\.)?(\\d{1,2})(?![0-9])");
    private static final Pattern IMAGE_TAG_VERSION = Pattern.compile("^(?:1\\.)?(\\d{1,2})(?![0-9])(?:[.u+_-]|$)");

    static RuleInfo meta(String id, String name, String title, Severity severity, double hours, String remediation,
                         String recipe, String reference) {
        return new RuleInfo(id, name, title, io.quietstack.sb4.model.Category.JDK, severity, hours, remediation, recipe, reference);
    }

    /** A {@code -XX:} flag occurrence: the sign ({@code +}, {@code -} or empty for value flags), name and value. */
    record JvmFlagHit(String sign, String name, String value) {
        boolean isOn() {
            return "+".equals(sign);
        }

        boolean isOff() {
            return "-".equals(sign);
        }

        String raw() {
            return "-XX:" + sign + name + (value == null ? "" : "=" + value);
        }
    }

    /** One comment-free string per raw line of a launch file, so line numbers stay 1:1 and commented flags never fire. */
    static List<String> effectiveLines(SourceFile file) {
        List<String> out = new ArrayList<>(file.lines().size());
        for (String raw : file.lines()) {
            out.add(YamlFlattener.stripComment(raw));
        }
        return out;
    }

    /** Every {@code -XX:} flag on a line, in order of appearance. */
    static List<JvmFlagHit> flags(String line) {
        List<JvmFlagHit> hits = new ArrayList<>();
        Matcher matcher = FLAG.matcher(line);
        while (matcher.find()) {
            String value = matcher.group(3);
            hits.add(new JvmFlagHit(matcher.group(1), matcher.group(2), value == null ? null : value));
        }
        return hits;
    }

    static boolean hasFlag(String line, String name) {
        for (JvmFlagHit hit : flags(line)) {
            if (hit.name().equals(name)) {
                return true;
            }
        }
        return false;
    }

    /** Dockerfiles, launch scripts and manifests — every file that may carry JVM options. */
    static List<SourceFile> launchFiles(ProjectScan project) {
        List<SourceFile> files = new ArrayList<>();
        files.addAll(project.files(FileKind.DOCKERFILE));
        files.addAll(project.files(FileKind.SCRIPT));
        files.addAll(project.files(FileKind.YAML));
        return files;
    }

    static boolean projectHasFlag(ProjectScan project, String name) {
        for (SourceFile file : launchFiles(project)) {
            for (String line : effectiveLines(file)) {
                if (hasFlag(line, name)) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean projectHasAddOpens(ProjectScan project) {
        for (SourceFile file : launchFiles(project)) {
            for (String line : effectiveLines(file)) {
                if (ADD_OPENS.matcher(line).find()) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean projectHasMaxRamPercentage(ProjectScan project) {
        for (SourceFile file : launchFiles(project)) {
            for (String line : effectiveLines(file)) {
                if (MAX_RAM_PERCENTAGE.matcher(line).find()) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean projectHasContainerImage(ProjectScan project) {
        return !project.files(FileKind.DOCKERFILE).isEmpty();
    }

    /**
     * JDK major version carried by a base image reference such as {@code openjdk:8u212-jre-alpine},
     * {@code eclipse-temurin:17-jre} or {@code mcr.microsoft.com/openjdk/jdk:11}, or null when the
     * reference is not a JDK image or names no version.
     */
    static Integer jdkMajorOfImage(String reference) {
        String image = reference;
        String tag = "latest";
        int colon = reference.lastIndexOf(':');
        int slash = reference.lastIndexOf('/');
        if (colon > slash) {
            image = reference.substring(0, colon);
            tag = reference.substring(colon + 1);
        }
        if (!JDK_IMAGE.matcher(image).find() && !JDK_IMAGE.matcher(tag).find()) {
            return null;
        }
        Matcher byName = IMAGE_TAG_JDK.matcher(tag);
        if (byName.find()) {
            return Integer.valueOf(byName.group(1));
        }
        if (!JDK_IMAGE.matcher(image).find()) {
            return null;
        }
        Matcher byVersion = IMAGE_TAG_VERSION.matcher(tag);
        if (byVersion.find()) {
            return Integer.valueOf(byVersion.group(1));
        }
        return null;
    }

    /**
     * Major version of a Java release string such as {@code 1.8}, {@code 8}, {@code 11}, {@code 17}, {@code 21}; null when unknown.
     * Overlong numbers such as 99999999999 are treated as invalid (null) instead of aborting the scan with a NumberFormatException.
     */
    static Integer javaMajor(String release) {
        if (release == null) {
            return null;
        }
        String trimmed = release.trim();
        Matcher matcher = Pattern.compile("^1\\.(\\d+)$").matcher(trimmed);
        if (matcher.matches()) {
            return parseMajor(matcher.group(1));
        }
        matcher = Pattern.compile("^(\\d+)").matcher(trimmed);
        if (matcher.find()) {
            return parseMajor(matcher.group(1));
        }
        return null;
    }

    /** Parses a major version: more than 9 digits or an Integer overflow yields null (unknown) without throwing. */
    private static Integer parseMajor(String digits) {
        if (digits == null || digits.isEmpty() || digits.length() > 9) {
            return null;
        }
        try {
            // 超长版本号（如 99999999999）视为非法版本号返回 null，避免 NumberFormatException 中止整次扫描
            return Integer.valueOf(digits);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Compares dotted versions: numeric runs numerically, pre-release suffixes ({@code -M5}, {@code -alpha}) rank below the release. */
    static int compareVersions(String a, String b) {
        List<String> ta = tokens(a);
        List<String> tb = tokens(b);
        int length = Math.max(ta.size(), tb.size());
        for (int i = 0; i < length; i++) {
            String x = i < ta.size() ? ta.get(i) : "";
            String y = i < tb.size() ? tb.get(i) : "";
            if (x.equals(y)) {
                continue;
            }
            boolean xNumeric = !x.isEmpty() && Character.isDigit(x.charAt(0));
            boolean yNumeric = !y.isEmpty() && Character.isDigit(y.charAt(0));
            if (xNumeric && yNumeric) {
                // 数字段按数值比较，但不直接用 Long.parseLong：超长版本号（99999999999...）会溢出抛异常并中止整扫
                return compareNumeric(x, y);
            }
            if (x.isEmpty() || y.isEmpty()) {
                return Integer.compare(releaseRank(x), releaseRank(y));
            }
            return x.compareTo(y);
        }
        return 0;
    }

    /** Compares two numeric version segments by length then lexicographically after stripping leading zeros, never overflowing. */
    private static int compareNumeric(String x, String y) {
        String a = stripLeadingZeros(x);
        String b = stripLeadingZeros(y);
        if (a.length() != b.length()) {
            return Integer.compare(a.length(), b.length());
        }
        return a.compareTo(b);
    }

    /** Strips leading zeros from a digit string, keeping one "0" for an all-zero value. */
    private static String stripLeadingZeros(String digits) {
        int i = 0;
        while (i < digits.length() - 1 && digits.charAt(i) == '0') {
            i++;
        }
        return digits.substring(i);
    }

    private static int releaseRank(String suffix) {
        if (suffix.isEmpty()) {
            return 1;
        }
        String lower = suffix.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("snapshot") || lower.contains("alpha") || lower.contains("beta") || lower.contains("rc")
                || lower.contains("-m") || lower.startsWith("m") || lower.contains("cr") || lower.contains("preview")) {
            return 0;
        }
        if (lower.contains("ga") || lower.contains("final") || lower.contains("release")) {
            return 2;
        }
        return 1;
    }

    private static List<String> tokens(String version) {
        List<String> tokens = new ArrayList<>();
        Matcher matcher = Pattern.compile("\\d+|\\D+").matcher(version);
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        return tokens;
    }

    /** Content of the parenthesis group that opens at {@code openIndex}, or null when the line does not close it. */
    static String insideParentheses(String line, int openIndex) {
        int depth = 0;
        for (int i = openIndex; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    return line.substring(openIndex + 1, i);
                }
            }
        }
        return null;
    }

    /** Splits an argument list on top-level commas; string literals appear as blank (they are stripped from code lines). */
    static List<String> splitArguments(String arguments) {
        List<String> parts = new ArrayList<>();
        if (arguments == null || arguments.isBlank()) {
            return parts;
        }
        int depth = 0;
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < arguments.length(); i++) {
            char c = arguments.charAt(i);
            if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            }
            if (c == ',' && depth == 0) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        parts.add(current.toString());
        return parts;
    }

    /** Base class for rules that look at the JVM options of launch files. */
    abstract static class AbstractJvmOptionsRule extends AbstractRule {
        protected AbstractJvmOptionsRule(RuleInfo info) {
            super(info, FileKind.DOCKERFILE, FileKind.SCRIPT, FileKind.YAML);
        }

        protected abstract void onLine(Rule.ScanContext ctx, String line, int lineNumber, List<Finding> out);

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = effectiveLines(ctx.file());
            for (int i = 0; i < lines.size(); i++) {
                onLine(ctx, lines.get(i), i + 1, out);
            }
            return out;
        }
    }
}
