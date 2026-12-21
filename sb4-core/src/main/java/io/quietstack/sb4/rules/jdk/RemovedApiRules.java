package io.quietstack.sb4.rules.jdk;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.inventory.BuildModel;
import io.quietstack.sb4.inventory.Dependency;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractJavaLineRule;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.source.FileKind;

/** APIs the JDK stopped shipping or sealed: Java EE modules, SecurityManager, Unsafe and other internal packages. */
public final class RemovedApiRules {
    private RemovedApiRules() {
    }

    /** JDK-003: Java EE modules that left the JDK in 11 (JEP 320) and JDK-8 internals nobody should have used. */
    public static final class RemovedJavaEePackages extends AbstractRule {
        static final Map<String, String> JAVA_PACKAGES = ordered(
                "javax.xml.bind.", "JAXB left the JDK in 11 (JEP 320) — add jakarta.xml.bind:jakarta.xml.bind-api and switch the import to jakarta.xml.bind",
                "javax.xml.ws.", "JAX-WS left the JDK in 11 (JEP 320) — use jakarta.xml.ws:jakarta.xml.ws-api and jakarta.xml.ws imports",
                "javax.jws.", "JAX-WS annotations left the JDK in 11 (JEP 320) — use jakarta.jws:jakarta.jws-api",
                "javax.activation.", "JAF left the JDK in 11 (JEP 320) — use jakarta.activation:jakarta.activation-api",
                "javax.corba.", "CORBA left the JDK in 11 (JEP 320) and has no Jakarta successor in Boot — remove the usage",
                "org.omg.", "CORBA left the JDK in 11 (JEP 320) and has no Jakarta successor in Boot — remove the usage",
                "sun.misc.BASE64Encoder", "never a supported API and gone since JDK 9 — use java.util.Base64.getEncoder()",
                "sun.misc.BASE64Decoder", "never a supported API and gone since JDK 9 — use java.util.Base64.getDecoder()",
                "com.sun.image.codec.", "the internal JPEG codec was removed in JDK 9 — use javax.imageio.ImageIO");
        static final Pattern JAVA_PATTERN = Pattern.compile("\\b(javax\\.xml\\.bind\\.|javax\\.xml\\.ws\\.|javax\\.jws\\.|javax\\.activation\\.|javax\\.corba\\.|org\\.omg\\."
                + "|sun\\.misc\\.BASE64Encoder|sun\\.misc\\.BASE64Decoder|com\\.sun\\.image\\.codec\\.)");
        static final Pattern FQN_USAGE = Pattern.compile("\\b(javax\\.xml\\.bind|javax\\.xml\\.ws|javax\\.jws|javax\\.activation|javax\\.corba|org\\.omg|com\\.sun\\.image\\.codec)\\.[\\w.]+"
                + "|\\bsun\\.misc\\.BASE64(Encoder|Decoder)\\b");
        /** coordinates → [minimum JDK-11-compatible version (null = none), note]. */
        static final Map<String, String[]> POM_DEPENDENCIES = new LinkedHashMap<>();

        static {
            POM_DEPENDENCIES.put("javax.xml.bind:jaxb-api", new String[] {"2.3",
                    "Java EE JAXB API: the JDK stopped shipping JAXB in 11 (JEP 320), so this jar needs a matching runtime "
                            + "(org.glassfish.jaxb:jaxb-runtime 2.3+) or the first marshal call fails with 'Implementation of JAXB-API has not been found'; "
                            + "for Boot 3/4 switch to jakarta.xml.bind:jakarta.xml.bind-api"});
            POM_DEPENDENCIES.put("javax.xml.ws:jaxws-api", new String[] {null,
                    "Java EE JAX-WS API without a runtime: the JDK stopped shipping it in 11 (JEP 320) — add a Metro/CXF runtime or move to jakarta.xml.ws"});
            POM_DEPENDENCIES.put("javax.jws:javax.jws-api", new String[] {null,
                    "Java EE JAX-WS annotation API: the JDK stopped shipping it in 11 (JEP 320) — use jakarta.jws:jakarta.jws-api"});
            POM_DEPENDENCIES.put("javax.activation:javax.activation-api", new String[] {null,
                    "Java EE JAF API: the JDK stopped shipping it in 11 (JEP 320) — use jakarta.activation:jakarta.activation-api (Boot 3/4 manages it)"});
            POM_DEPENDENCIES.put("javax.activation:activation", new String[] {null,
                    "JAF 1.1 jar from the JDK 6 era: the JDK stopped shipping JAF in 11 (JEP 320) — use jakarta.activation:jakarta.activation-api"});
            POM_DEPENDENCIES.put("javax.xml.soap:javax.xml.soap-api", new String[] {null,
                    "Java EE SAAJ API: the JDK stopped shipping it in 11 (JEP 320) and it needs a runtime (com.sun.xml.messaging.saaj:saaj-impl) — "
                            + "use jakarta.xml.soap:jakarta.xml.soap-api"});
        }

        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-003", "jdk8-ee-internal-packages",
                "Java EE packages and JDK 8 internals removed from the JDK (javax.xml.bind, javax.xml.ws, javax.activation, CORBA, sun.misc.BASE64*, com.sun.image.codec)",
                Severity.P0, 0.4,
                "Add the Jakarta artifact for the API you keep (jakarta.xml.bind-api, jakarta.xml.ws-api, jakarta.activation-api) or migrate to the "
                        + "jakarta.* namespace for Boot 3/4; replace sun.misc.BASE64Encoder/Decoder with java.util.Base64 and com.sun.image.codec with ImageIO.",
                JdkRuleSupport.RECIPE_JAKARTA_EE10, JdkRuleSupport.JEP_320);

        public RemovedJavaEePackages() {
            super(INFO, FileKind.JAVA, FileKind.POM, FileKind.GRADLE_BUILD);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            if (ctx.file().kind() == FileKind.JAVA) {
                return scanJava(ctx);
            }
            return scanBuildFile(ctx);
        }

        private List<Finding> scanJava(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = ctx.file().codeLines();
            for (int i = 0; i < lines.size(); i++) {
                String code = lines.get(i);
                Matcher prefixMatcher = JAVA_PATTERN.matcher(code);
                if (prefixMatcher.find()) {
                    String token = prefixMatcher.group(1);
                    out.add(finding(ctx, i + 1, quote(token) + " — " + noteFor(token), Severity.P0));
                    continue;
                }
                if (code.trim().startsWith("import")) {
                    continue;
                }
                Matcher usage = FQN_USAGE.matcher(code);
                if (usage.find()) {
                    String prefix = usage.group(1) != null ? usage.group(1) + "." : "sun.misc.BASE64" + usage.group(2);
                    out.add(finding(ctx, i + 1, usage.group() + " — " + noteFor(prefix), Severity.P0));
                }
            }
            return out;
        }

        private static String noteFor(String prefix) {
            for (Map.Entry<String, String> entry : JAVA_PACKAGES.entrySet()) {
                if (prefix.startsWith(entry.getKey()) || entry.getKey().startsWith(prefix)) {
                    return entry.getValue();
                }
            }
            return prefix + " left the JDK in 11 (JEP 320)";
        }

        /** Build-file half: Java EE API artifacts declared in a POM or Gradle build file. */
        private List<Finding> scanBuildFile(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            BuildModel model = ctx.facts().buildFile(ctx.file().relativePath());
            if (model == null) {
                return out;
            }
            for (Dependency dependency : model.dependencies()) {
                String[] spec = POM_DEPENDENCIES.get(dependency.coordinates());
                if (spec == null) {
                    continue;
                }
                Severity severity = Severity.P1;
                String versionNote = "";
                String rawVersion = dependency.version();
                // 先解析 ${...} 占位符（与 JDK-009 同口径）：解析成功才比较版本；解析不到按 P1「版本未知」提示，
                // 不能拿占位符原文按 ASCII 比较后误判成低于 2.3 的 P0（会让 Action 默认 fail-on: P0 的 CI 误红）。
                String resolvedVersion = model.resolvePlaceholder(rawVersion);
                if (spec[0] != null && rawVersion != null) {
                    if (resolvedVersion != null && JdkRuleSupport.compareVersions(resolvedVersion, spec[0]) < 0) {
                        severity = Severity.P0;
                        versionNote = resolvedVersion + " predates the JDK 11-compatible " + spec[0] + " line; ";
                    } else if (resolvedVersion == null) {
                        versionNote = rawVersion + " could not be resolved to a concrete version (inherited or undefined property) — version unknown, "
                                + "cannot verify the JDK 11-compatible " + spec[0] + " line; ";
                    }
                }
                out.add(finding(ctx, dependency.line(),
                        dependency.coordinates() + (rawVersion == null ? "" : ":" + rawVersion) + " — " + versionNote + spec[1]
                                + (dependency.isTestScope() ? " (test scope)" : ""),
                        severity));
            }
            return out;
        }

        private static String quote(String token) {
            return token.endsWith(".") ? token + "*" : token;
        }

        private static Map<String, String> ordered(String... pairs) {
            Map<String, String> map = new LinkedHashMap<>();
            for (int i = 0; i + 1 < pairs.length; i += 2) {
                map.put(pairs[i], pairs[i + 1]);
            }
            return java.util.Collections.unmodifiableMap(map);
        }
    }

    /** JDK-004. */
    public static final class SecurityManagerAndThreadStop extends AbstractRule {
        static final Pattern SECURITY_MANAGER = Pattern.compile("\\bSecurityManager\\b");
        static final Pattern ACCESS_CONTROLLER = Pattern.compile(
                "\\b(AccessController|PrivilegedAction|PrivilegedExceptionAction|AccessControlContext|SubjectDomainCombiner)\\b|\\bjava\\.security\\.Policy\\b");
        static final Pattern THREAD_VARIABLE = Pattern.compile("\\b(Thread|ThreadGroup)\\s+(\\w+)\\s*(?=[=;),]|$)");
        static final Pattern THREAD_DIRECT = Pattern.compile(
                "(?:Thread\\.currentThread\\(\\)|new\\s+(?:Thread|ThreadGroup)\\s*\\([^)]*\\))\\s*\\.\\s*(stop|suspend|resume)\\s*\\(");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-004", "security-manager-thread-stop",
                "SecurityManager / AccessController (JEP 411, disabled by JEP 486) and Thread.stop()/suspend()/resume()",
                Severity.P0, 0.5,
                "Remove the SecurityManager, Policy and AccessController.doPrivileged code: JDK 24+ throws UnsupportedOperationException from "
                        + "System.setSecurityManager and doPrivileged no longer restricts anything. Replace Thread.stop/suspend/resume with interrupt() and cooperative "
                        + "cancellation (suspend/resume are compile errors on 21/25, stop() throws at runtime).",
                null, JdkRuleSupport.JEP_411);

        public SecurityManagerAndThreadStop() {
            super(INFO, FileKind.JAVA);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = ctx.file().codeLines();
            Set<String> threadNames = new LinkedHashSet<>();
            for (String code : lines) {
                Matcher variable = THREAD_VARIABLE.matcher(code);
                while (variable.find()) {
                    threadNames.add(variable.group(2));
                }
            }
            List<Pattern> threadVariables = new ArrayList<>();
            for (String name : threadNames) {
                threadVariables.add(Pattern.compile("\\b" + Pattern.quote(name) + "\\s*\\.\\s*(stop|suspend|resume)\\s*\\("));
            }
            for (int i = 0; i < lines.size(); i++) {
                String code = lines.get(i);
                if (SECURITY_MANAGER.matcher(code).find()) {
                    out.add(finding(ctx, i + 1,
                            "SecurityManager is terminally deprecated (JEP 411) and permanently disabled in JDK 24 (JEP 486): System.setSecurityManager throws "
                                    + "UnsupportedOperationException and getSecurityManager() always returns null — remove the check and the policy code", Severity.P0));
                }
                Matcher privileged = ACCESS_CONTROLLER.matcher(code);
                if (privileged.find()) {
                    String token = privileged.group(1) != null ? privileged.group(1) : privileged.group();
                    out.add(finding(ctx, i + 1,
                            token + " is terminally deprecated (JEP 411) and a no-op once a SecurityManager cannot be installed (JEP 486, JDK 24): "
                                    + "code relying on it for privilege separation silently runs unprivileged — delete the privileged block or move to a real sandbox",
                            Severity.P0));
                }
                Matcher direct = THREAD_DIRECT.matcher(code);
                while (direct.find()) {
                    out.add(finding(ctx, i + 1, threadMessage(direct.group(1)), Severity.P0));
                }
                for (Pattern pattern : threadVariables) {
                    Matcher call = pattern.matcher(code);
                    while (call.find()) {
                        out.add(finding(ctx, i + 1, threadMessage(call.group(1)), Severity.P0));
                    }
                }
            }
            return out;
        }

        static String threadMessage(String method) {
            return switch (method) {
                case "stop" -> "Thread.stop() throws UnsupportedOperationException since JDK 19 (JEP 411) and stop(Throwable) is gone — signal cancellation with "
                        + "interrupt() and cooperative checks instead of forcing the thread to die";
                default -> "Thread." + method + "() was removed in JDK 20 (JEP 411) — compile error on JDK 21/25; replace the suspend/resume pair with a lock, "
                        + "latch or BlockingQueue handshake";
            };
        }
    }

    /** JDK-005. */
    public static final class UnsafeMemoryAccess extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\bsun\\.misc\\.Unsafe\\b|\\bgetUnsafe\\s*\\(|\\btheUnsafe\\b|\\bgetDeclaredField\\s*\\("
                + "|\\.\\s*(objectFieldOffset|defineAnonymousClass|compareAndSwapObject|putOrderedObject|throwException|allocateMemory|freeMemory)\\s*\\(");
        static final Pattern THE_UNSAFE_LITERAL = Pattern.compile("\"\\s*theUnsafe\\s*\"");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-005", "sun-misc-unsafe",
                "Direct sun.misc.Unsafe memory and field access (JEP 471 deprecation, JEP 498 terminal warnings in JDK 24)",
                Severity.P0, 1.0,
                "Replace field offsets and off-heap access with VarHandle (JEP 456) or the FFM API (JEP 454); for library code upgrade the library instead of "
                        + "patching it. Run the service with -XX:+WarnUnsafeMemoryAccess=false only as a short-term bridge, never as the fix.",
                null, JdkRuleSupport.JEP_471);

        public UnsafeMemoryAccess() {
            super(INFO, PATTERN);
        }

        @Override
        protected boolean onePerLine() {
            return true;
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String token = matcher.group();
            if (token.contains("getDeclaredField") && !THE_UNSAFE_LITERAL.matcher(ctx.rawLine(lineNumber)).find()) {
                return null;
            }
            return token.replaceAll("\\s+", "") + " — sun.misc.Unsafe memory-access methods are deprecated for removal (JEP 471, JDK 23) and print a terminal "
                    + "warning on first use in JDK 24+ (JEP 498); offsets taken from JDK 8 field layouts (String.value, ArrayList.elementData) silently point at the "
                    + "wrong fields on 21/25 — use VarHandle (JEP 456) or the FFM API (JEP 454)";
        }
    }

    /** JDK-016. */
    public static final class InternalApiUsage extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\bjavax\\.xml\\.soap(?:\\.[\\w.]+)?|\\bsun\\.reflect\\.Reflection\\b|\\bsun\\.nio\\.ch\\.DirectBuffer\\b"
                + "|\\bcom\\.sun\\.xml\\.internal\\.[\\w.]+");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-016", "jdk-internal-api-usage",
                "javax.xml.soap, sun.reflect.Reflection, sun.nio.ch.DirectBuffer and com.sun.xml.internal usage (removed from the JDK or strongly encapsulated)",
                Severity.P1, 0.5,
                "Move SAAJ code to jakarta.xml.soap:jakarta.xml.soap-api, replace Reflection.getCallerClass with StackWalker (JEP 259), drop DirectBuffer cleaner "
                        + "hacks in favour of java.lang.ref.Cleaner or library upgrades, and use jakarta.xml.bind with org.glassfish.jaxb:jaxb-runtime instead of "
                        + "com.sun.xml.internal. --add-exports java.base/sun.nio.ch=ALL-UNNAMED is a bridge, not a fix.",
                JdkRuleSupport.RECIPE_JAKARTA_EE10, JdkRuleSupport.JEP_261);

        public InternalApiUsage() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String token = matcher.group();
            if (token.startsWith("javax.xml.soap")) {
                return token + " — SAAJ left the JDK in 11 (JEP 320): the import fails to compile unless jakarta.xml.soap:jakarta.xml.soap-api is on the classpath; "
                        + "use the jakarta.xml.soap namespace";
            }
            if (token.startsWith("sun.reflect.Reflection")) {
                return "sun.reflect.Reflection — getCallerClass(int) was removed in JDK 9 and the class is terminally deprecated; use StackWalker (JEP 259) "
                        + "or MethodHandles.Lookup.lookupClass()";
            }
            if (token.startsWith("sun.nio.ch.DirectBuffer")) {
                return "sun.nio.ch.DirectBuffer — sun.nio.ch is not exported by java.base (JEP 261): the cast fails with IllegalAccessError on JDK 9+ unless every "
                        + "launch file passes --add-exports java.base/sun.nio.ch=ALL-UNNAMED — use java.lang.ref.Cleaner or upgrade the library that reaches into it";
            }
            return token + " — JDK-internal JAXB runtime, strongly encapsulated since JDK 9 (JEP 261): IllegalAccessError at runtime — use jakarta.xml.bind with "
                    + "org.glassfish.jaxb:jaxb-runtime";
        }
    }

    static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new RemovedJavaEePackages());
        rules.add(new SecurityManagerAndThreadStop());
        rules.add(new UnsafeMemoryAccess());
        rules.add(new InternalApiUsage());
        return rules;
    }
}
