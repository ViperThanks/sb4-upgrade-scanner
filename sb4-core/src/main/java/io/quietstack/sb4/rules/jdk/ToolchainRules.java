package io.quietstack.sb4.rules.jdk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.inventory.BuildModel;
import io.quietstack.sb4.inventory.BuildPlugin;
import io.quietstack.sb4.inventory.Dependency;
import io.quietstack.sb4.inventory.GradleModel;
import io.quietstack.sb4.inventory.PomModel;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractJavaLineRule;
import io.quietstack.sb4.rules.AbstractBuildFileRule;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.source.FileKind;
import io.quietstack.sb4.source.XmlText;

/** Build toolchain and dependency pins that break a JDK 21/25 build or runtime before any code rule fires. */
public final class ToolchainRules {
    private ToolchainRules() {
    }

    /** JDK-009. */
    public static final class LegacyBytecodeLibraries extends AbstractBuildFileRule {
        /** groupId, artifactId prefix, minimum version (null = every version is a finding), note. */
        record Library(String groupId, String artifactPrefix, String minimumVersion, String note) {
        }

        static final List<Library> LIBRARIES = List.of(
                new Library("org.projectlombok", "lombok", "1.18.30",
                        "Lombok hooks javac internals: versions before 1.18.30 fail on JDK 21 (NoSuchFieldError on JCImport, 'Unable to load class file') — "
                                + "set lombok.version to 1.18.30 or later"),
                new Library("com.alibaba", "fastjson", "2.0.0",
                        "fastjson 1.x is out of maintenance and its Unsafe/ASM paths choke on JDK 21 class files (major 65) — move to com.alibaba.fastjson2:fastjson2"),
                new Library("cglib", "cglib", null,
                        "the standalone CGLIB library is dead (3.3.0, 2019) and embeds an ASM release that cannot read JDK 17+ class files; Spring 6+/Boot 3 ship their "
                                + "own repackaged cglib — remove it or switch to Byte Buddy"),
                new Library("org.ow2.asm", "asm", "9.5",
                        "ASM 9.5 is the first release that parses Java 21 class files (major 65); older versions throw 'Unsupported class file major version 65' at runtime — "
                                + "upgrade to 9.6 or later"),
                new Library("org.codehaus.groovy", "groovy", "4.0.0",
                        "Groovy 3.x predates JDK 17: its class reader rejects class files above major 60 and its metaclass caching breaks on 21 — upgrade to Groovy 4.0.x"),
                new Library("org.javassist", "javassist", "3.29.0",
                        "Javassist 3.29 added Java 21 class file support; older versions throw IOException 'invalid constant type' or 'unsupported major version' on JDK 21+ — "
                                + "upgrade to 3.29.0-GA or later"),
                new Library("com.esotericsoftware", "kryo", "5.4.0",
                        "Kryo 5.4 is the first release that supports JDK 21 (Unsafe access paths and record support fixed); older releases fail with IllegalAccessError or "
                                + "corrupt data on 17+ — upgrade to 5.4 or later"),
                new Library("net.bytebuddy", "byte-buddy", "1.14.9",
                        "Byte Buddy 1.14.9 added Java 21 (class file 65) support; older versions fail Mockito, Hibernate and MockMvc with 'Java 21 (65) is not supported by the "
                                + "current version of Byte Buddy' — upgrade to 1.14.9 or later"));

        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-009", "legacy-bytecode-libraries",
                "Bytecode/reflection libraries incompatible with JDK 21/25 (Lombok < 1.18.30, fastjson 1.x, cglib, ASM < 9.5, Groovy < 4, Javassist < 3.29, Kryo < 5.4, Byte Buddy < 1.14.9)",
                Severity.P0, 0.5,
                "Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a "
                        + "NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with "
                        + "`mvn dependency:tree` after the bump.",
                JdkRuleSupport.RECIPE_UPGRADE_DEPENDENCY, "https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html");

        public LegacyBytecodeLibraries() {
            super(INFO);
        }

        @Override
        protected void onDependency(Dependency dependency, Rule.ScanContext ctx, List<Finding> out) {
            BuildModel model = ctx.facts().buildFile(ctx.file().relativePath());
            for (Library library : LIBRARIES) {
                if (!library.groupId().equals(dependency.groupId()) || !dependency.artifactId().startsWith(library.artifactPrefix())) {
                    continue;
                }
                if (exactArtifact(library) && !dependency.artifactId().equals(library.artifactPrefix())) {
                    continue;
                }
                String version = model.resolvePlaceholder(dependency.version());
                if (version == null) {
                    String parent = ctx.facts().bootParentVersion();
                    Integer parentMajor = parent == null ? null : JdkRuleSupport.javaMajor(parent);
                    if ("lombok".equals(library.artifactPrefix()) && parentMajor != null && parentMajor <= 2) {
                        String managed = model.isGradle()
                                ? "the Spring Boot Gradle plugin " + parent + " (with io.spring.dependency-management) manages 1.18.24 or older, which fails on JDK 21 — "
                                        + "pin 1.18.30 or newer in libs.versions.toml"
                                : "spring-boot-starter-parent " + parent + " manages 1.18.24 or older, which fails on JDK 21 — "
                                        + "set <lombok.version>1.18.30</lombok.version> (or newer)";
                        out.add(finding(ctx, dependency.line(), "org.projectlombok:lombok has no version: " + managed + scope(dependency), Severity.P0));
                    }
                    continue;
                }
                if (library.minimumVersion() != null && JdkRuleSupport.compareVersions(version, library.minimumVersion()) >= 0) {
                    continue;
                }
                out.add(finding(ctx, dependency.line(),
                        dependency.coordinates() + ":" + version + " — " + library.note() + scope(dependency), Severity.P0));
            }
        }

        private static String scope(Dependency dependency) {
            return dependency.isTestScope() ? " (test scope)" : "";
        }

        /** Lombok, fastjson and Javassist are single artifacts; cglib, asm, groovy, kryo and byte-buddy are families with a shared prefix. */
        private static boolean exactArtifact(Library library) {
            return library.artifactPrefix().equals("lombok") || library.artifactPrefix().equals("fastjson") || library.artifactPrefix().equals("javassist");
        }
    }

    /** JDK-012. */
    public static final class JavaxAnnotationRemnants extends AbstractRule {
        static final Pattern PATTERN = Pattern.compile("\\bjavax\\.annotation\\.(?:security\\.)?([A-Z]\\w*)");
        static final Pattern LIFECYCLE = Pattern.compile("PostConstruct|PreDestroy");
        static final Pattern JSR_305 = Pattern.compile("Nullable|Nonnull|Nonnegative|CheckForNull|ParametersAreNonnullByDefault|MatchesPattern|RegEx|PropertyKey|MetaAnnotationProcessor");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-012", "javax-annotation-remnants",
                "javax.annotation.PostConstruct/PreDestroy/Resource/Generated/Nullable (left the JDK in 11; Boot 3+ only processes jakarta.annotation, JSR-305 has no successor)",
                Severity.P0, 0.2,
                "Switch lifecycle and injection annotations to jakarta.annotation (Boot 3/4 manages jakarta.annotation-api): javax @PostConstruct/@PreDestroy are never "
                        + "invoked and javax @Resource fields stay null. Move JSR-305 nullness annotations to org.jspecify:jspecify (org.jspecify.annotations.Nullable) "
                        + "or Spring's own @Nullable.",
                JdkRuleSupport.RECIPE_JAKARTA_EE10, JdkRuleSupport.BOOT3_MIGRATION);

        public JavaxAnnotationRemnants() {
            super(INFO, FileKind.JAVA, FileKind.POM, FileKind.GRADLE_BUILD);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            if (ctx.file().kind() == FileKind.JAVA) {
                return new JavaPart().scan(ctx);
            }
            return scanBuildFile(ctx);
        }

        private List<Finding> scanBuildFile(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            BuildModel model = ctx.facts().buildFile(ctx.file().relativePath());
            if (model == null) {
                return out;
            }
            for (Dependency dependency : model.dependencies()) {
                if (dependency.coordinates().equals("javax.annotation:javax.annotation-api")) {
                    out.add(finding(ctx, dependency.line(),
                            "javax.annotation:javax.annotation-api is only needed while javax.annotation imports remain: it is not managed by Boot 3/4 and it hides the "
                                    + "lifecycle trap (javax @PostConstruct is never invoked) — replace with jakarta.annotation:jakarta.annotation-api", Severity.P1));
                } else if (dependency.coordinates().equals("com.google.code.findbugs:jsr305")) {
                    out.add(finding(ctx, dependency.line(),
                            "com.google.code.findbugs:jsr305 carries javax.annotation.Nullable/Nonnull with no Jakarta successor — migrate usages to org.jspecify:jspecify "
                                    + "and drop the dependency", Severity.P1));
                }
            }
            return out;
        }

        /** Java half: import lines and fully qualified usages of javax.annotation.*. */
        static final class JavaPart extends AbstractJavaLineRule {
            JavaPart() {
                super(INFO, PATTERN);
            }

            @Override
            protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
                String name = matcher.group(1);
                String token = matcher.group();
                if (LIFECYCLE.matcher(name).matches()) {
                    return token + ": Boot 3+ processes only jakarta.annotation." + name + " — the javax variant compiles but the lifecycle callback is never invoked; "
                            + "switch the import to jakarta.annotation." + name;
                }
                if ("Resource".equals(name)) {
                    return token + ": Boot 3+ injects only jakarta.annotation.Resource — javax @Resource fields stay null at runtime; switch the import to jakarta.annotation.Resource";
                }
                if ("Generated".equals(name)) {
                    return token + " left the JDK in 11 (JEP 320) — use jakarta.annotation.Generated (or javax.annotation.processing.Generated since JDK 9)";
                }
                if (JSR_305.matcher(name).matches()) {
                    return token + " (JSR-305) has no Jakarta successor: jsr305 is compile-only and abandoned — use org.jspecify.annotations." + name
                            + " or Spring's own @Nullable/@NonNull";
                }
                return token + " left the JDK in 11 (JEP 320) — use the jakarta.annotation equivalent (Jakarta EE 9+ namespace)";
            }
        }
    }

    /** JDK-019. */
    public static final class PinnedToolchain extends AbstractRule {
        static final Pattern SOURCE_TARGET = Pattern.compile("<\\s*(source|target|maven\\.compiler\\.source|maven\\.compiler\\.target)\\s*>\\s*([^<]+?)\\s*<");
        static final Pattern RELEASE = Pattern.compile("<\\s*(release|maven\\.compiler\\.release|java\\.version|jdk\\.version|maven\\.compiler\\.jdk)\\s*>\\s*([^<]+?)\\s*<");
        static final Pattern FROM = Pattern.compile("(?i)^\\s*FROM\\s+(?:--platform=\\S+\\s+)?(\\S+)");
        static final String COMPILER = "maven-compiler-plugin";
        static final String SUREFIRE = "maven-surefire-plugin";
        static final String COMPILER_MIN = "3.11.0";
        static final String SUREFIRE_MIN = "3.0.0";
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-019", "pinned-toolchain",
                "Maven or Gradle compiler pinned below release 17 (source/target 1.8, sourceCompatibility 1.8, toolchain 8), maven-compiler-plugin < 3.11, maven-surefire-plugin < 3.0, Gradle wrapper < 8.5, or a base image below JDK 21",
                Severity.P1, 0.3,
                "Set <maven.compiler.release>21</maven.compiler.release> (or java.version 21) instead of source/target so javac guards API usage with --release (JEP 247); "
                        + "in Gradle use a 21 toolchain or options.release.set(21) instead of sourceCompatibility; pin maven-compiler-plugin 3.13+ and "
                        + "maven-surefire-plugin 3.2+ (Boot 3/4 manage them); run Gradle 8.5+ on JDK 21; move every Dockerfile base image to a JDK 21+ tag.",
                JdkRuleSupport.RECIPE_UPGRADE_JAVA21, JdkRuleSupport.JEP_247);

        public PinnedToolchain() {
            super(INFO, FileKind.POM, FileKind.GRADLE_BUILD, FileKind.DOCKERFILE);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            if (ctx.file().kind() == FileKind.DOCKERFILE) {
                return scanDockerfile(ctx);
            }
            if (ctx.file().kind() == FileKind.GRADLE_BUILD) {
                return scanGradle(ctx);
            }
            List<Finding> out = new ArrayList<>();
            PomModel pom = ctx.facts().pom(ctx.file().relativePath());
            if (pom == null) {
                return out;
            }
            scanPlugins(pom, ctx, out);
            // raw-line pass: comment-free so a commented-out <source>1.8</source> or <java.version> never fires
            List<String> lines = XmlText.withoutComments(ctx.file().lines());
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                Matcher sourceTarget = SOURCE_TARGET.matcher(line);
                while (sourceTarget.find()) {
                    out.add(finding(ctx, i + 1,
                            "<" + sourceTarget.group(1) + ">" + sourceTarget.group(2) + "</…> on a JDK 21/25 build: javac still links against the JDK 21 API (no --release guard, "
                                    + "JEP 247), so code using newer APIs compiles and fails on older JDKs, and the plugin warns 'source value 8 is obsolete' — replace with "
                                    + "<maven.compiler.release>21</maven.compiler.release>", Severity.P1));
                }
                Matcher release = RELEASE.matcher(line);
                while (release.find()) {
                    Integer major = JdkRuleSupport.javaMajor(release.group(2));
                    if (major == null || major >= 17) {
                        continue;
                    }
                    out.add(finding(ctx, i + 1,
                            "<" + release.group(1) + ">" + release.group(2) + "</…> pins the build to Java " + major + ": Boot 3 needs 17 and the JDK 21/25 target needs 21 — "
                                    + "raise it to 21 (maven.compiler.release) before touching the base image", Severity.P1));
                }
            }
            out.sort(java.util.Comparator.comparingInt(Finding::line).thenComparing(Finding::message));
            return out;
        }

        /** Gradle: sourceCompatibility / targetCompatibility without --release, toolchains below 17 and wrapper distributions that cannot run on JDK 21. */
        private List<Finding> scanGradle(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            GradleModel model = ctx.facts().gradle(ctx.file().relativePath());
            if (model == null) {
                return out;
            }
            boolean releaseConfigured = model.toolchainPins().stream().anyMatch(pin -> pin.kind() == GradleModel.PinKind.RELEASE);
            for (GradleModel.ToolchainPin pin : model.toolchainPins()) {
                Integer major = JdkRuleSupport.javaMajor(pin.value());
                if (pin.kind() == GradleModel.PinKind.SOURCE_TARGET && !releaseConfigured) {
                    out.add(finding(ctx, pin.line(),
                            pin.name() + " = " + pin.value() + " on a JDK 21/25 build: javac still links against the JDK running the build (no --release guard, JEP 247), so code "
                                    + "using newer APIs compiles and fails on older JDKs — replace with options.release.set(21) on the JavaCompile tasks or a "
                                    + "JavaLanguageVersion.of(21) toolchain", Severity.P1));
                } else if (pin.kind() == GradleModel.PinKind.RELEASE && major != null && major < 17) {
                    out.add(finding(ctx, pin.line(),
                            pin.name() + " " + pin.value() + " pins the build to Java " + major + ": Boot 3 needs 17 and the JDK 21/25 target needs 21 — raise it to 21 "
                                    + "(toolchain { languageVersion = JavaLanguageVersion.of(21) }) before touching the base image", Severity.P1));
                } else if (pin.kind() == GradleModel.PinKind.GRADLE_WRAPPER) {
                    String needed;
                    if (GradleModel.compareGradleVersion(pin.value(), 7, 3) < 0) {
                        needed = "Gradle 7.3 is the first release that runs on JDK 17 and 8.5 the first that runs on JDK 21";
                    } else if (GradleModel.compareGradleVersion(pin.value(), 8, 5) < 0) {
                        needed = "Gradle 8.5 is the first release that runs on JDK 21 (the JDK 21/25 target)";
                    } else {
                        continue;
                    }
                    out.add(finding(ctx, pin.line(),
                            "gradle-wrapper.properties pins Gradle " + pin.value() + ", which cannot run the build on the target JDK: " + needed
                                    + " — the build dies before compiling ('Unsupported class file major version'); regenerate the wrapper with a current Gradle",
                            Severity.P1));
                }
            }
            out.sort(java.util.Comparator.comparingInt(Finding::line).thenComparing(Finding::message));
            return out;
        }

        /**
         * Scans POM plugins and resolves the effective version: an explicit {@code <plugins>} version first, then the
         * same-name {@code <pluginManagement>} version, then the Boot 2.x parent inheritance. A pluginManagement entry
         * is evaluated alone only when no explicit version of the same plugin exists, avoiding duplicate findings;
         * {@code ${...}} placeholders resolve through the POM properties and stay unknown when unresolved.
         */
        private void scanPlugins(PomModel pom, Rule.ScanContext ctx, List<Finding> out) {
            Map<String, BuildPlugin> managed = new LinkedHashMap<>();
            Set<String> explicit = new HashSet<>();
            for (BuildPlugin plugin : pom.plugins()) {
                if (plugin.managed()) {
                    managed.putIfAbsent(plugin.artifactId(), plugin);
                } else if (plugin.version() != null) {
                    explicit.add(plugin.artifactId());
                }
            }
            for (BuildPlugin plugin : pom.plugins()) {
                if (plugin.managed()) {
                    // 已有显式版本声明时由显式声明负责比较，避免重复 finding
                    if (!explicit.contains(plugin.artifactId())) {
                        onPlugin(plugin, resolvePluginVersion(pom, plugin.version()), ctx, pom, out);
                    }
                    continue;
                }
                if (plugin.version() != null) {
                    onPlugin(plugin, resolvePluginVersion(pom, plugin.version()), ctx, pom, out);
                    continue;
                }
                BuildPlugin managedPlugin = managed.get(plugin.artifactId());
                if (managedPlugin != null) {
                    // 未写版本的插件回查 pluginManagement：若显式声明未重复处理，只在 managed 条目缺失时才需要在这里评估
                    if (explicit.contains(plugin.artifactId())) {
                        continue;
                    }
                    // managed 条目本身会在上面的循环中评估；这里跳过，避免同一条 managed 版本报两次
                    continue;
                }
                onPlugin(plugin, null, ctx, pom, out);
            }
        }

        /** Resolves a {@code ${property}} placeholder in a plugin version; returns null (unknown) when it cannot be resolved. */
        private static String resolvePluginVersion(PomModel pom, String rawVersion) {
            if (rawVersion == null) {
                return null;
            }
            return pom.resolvePlaceholder(rawVersion);
        }

        private void onPlugin(BuildPlugin plugin, String version, Rule.ScanContext ctx, PomModel pom, List<Finding> out) {
            String minimum = null;
            String note = null;
            boolean surefire = false;
            if (plugin.artifactId().equals(COMPILER)) {
                minimum = COMPILER_MIN;
                note = "the first release validated on JDK 19+; older releases rely on plexus-compiler versions that break on JDK 21/25 and mishandle --release and <parameters>";
            } else if (plugin.artifactId().equals(SUREFIRE)) {
                minimum = SUREFIRE_MIN;
                surefire = true;
                note = "the 2.x forked booter fails on JDK 17+ ('The forked VM terminated without properly saying goodbye', module-path and reflective-access errors)";
            }
            if (minimum == null) {
                return;
            }
            String recommended = surefire ? "3.2.5" : "3.13.0";
            String origin = plugin.managed() ? " (pluginManagement)" : "";
            if (version == null) {
                // 显式写了无法解析的占位符：版本未知，不按 ASCII 比较误报；只有完全没写版本才回退 parent 继承口径
                if (plugin.version() != null) {
                    return;
                }
                String parent = ctx.facts().bootParentVersion();
                Integer parentMajor = parent == null ? null : JdkRuleSupport.javaMajor(parent);
                if (parentMajor == null || parentMajor > 2 || !pom.path().equals("pom.xml")) {
                    return;
                }
                out.add(finding(ctx, plugin.line(),
                        plugin.artifactId() + " version inherited from spring-boot-starter-parent " + parent + " (" + (surefire ? "2.22.x" : "3.10.x or older") + "): " + note
                                + " — pin " + recommended + " or newer explicitly", Severity.P1));
                return;
            }
            if (JdkRuleSupport.compareVersions(version, minimum) >= 0) {
                return;
            }
            out.add(finding(ctx, plugin.line(),
                    plugin.artifactId() + " " + version + origin + " is older than " + minimum + ": " + note + " — pin " + recommended + " or newer", Severity.P1));
        }

        private List<Finding> scanDockerfile(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = JdkRuleSupport.effectiveLines(ctx.file());
            Integer buildMajor = JdkRuleSupport.javaMajor(ctx.facts().javaRelease());
            for (int i = 0; i < lines.size(); i++) {
                Matcher from = FROM.matcher(lines.get(i));
                if (!from.find()) {
                    continue;
                }
                String image = from.group(1);
                Integer imageMajor = JdkRuleSupport.jdkMajorOfImage(image);
                if (imageMajor == null || imageMajor >= 21) {
                    continue;
                }
                if (buildMajor != null && buildMajor > imageMajor) {
                    out.add(finding(ctx, i + 1,
                            "base image " + image + " carries JDK " + imageMajor + " while the build targets Java " + ctx.facts().javaRelease() + ": every class compiled for "
                                    + "release " + buildMajor + " fails with UnsupportedClassVersionError on this JVM — move the base to a JDK " + buildMajor + "+ image "
                                    + "(eclipse-temurin:21-jre or your vendor's equivalent)", Severity.P0));
                } else {
                    out.add(finding(ctx, i + 1,
                            "base image " + image + " is pinned to JDK " + imageMajor + ": the JDK 21/25 upgrade needs a JDK 21+ base image — switch to eclipse-temurin:21-jre "
                                    + "(or 25-jre, or your vendor's equivalent) in the same change as the compiler release", Severity.P1));
                }
            }
            return out;
        }
    }

    static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new LegacyBytecodeLibraries());
        rules.add(new JavaxAnnotationRemnants());
        rules.add(new PinnedToolchain());
        return rules;
    }
}
