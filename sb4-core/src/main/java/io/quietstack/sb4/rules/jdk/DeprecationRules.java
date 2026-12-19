package io.quietstack.sb4.rules.jdk;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractJavaLineRule;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.source.FileKind;

/** Deprecated-for-removal APIs that still compile on JDK 25 but warn, throw or are scheduled to disappear. */
public final class DeprecationRules {
    private DeprecationRules() {
    }

    /** JDK-010. */
    public static final class FinalizeOverride extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\bvoid\\s+finalize\\s*\\(\\s*\\)");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-010", "finalize-override",
                "finalize() override (deprecated for removal by JEP 421 in JDK 18)",
                Severity.P1, 0.5,
                "Use try-with-resources / AutoCloseable for scarce resources and java.lang.ref.Cleaner for native memory; delete the finalize() override. "
                        + "Finalizers run on a single thread with no ordering guarantee and JDK 18+ prints a warning on first use.",
                null, JdkRuleSupport.JEP_421);

        public FinalizeOverride() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "finalize() override is deprecated for removal (JEP 421, JDK 18): it runs on the single finalizer thread with no ordering guarantee and is ignored by "
                    + "virtual-thread code — use AutoCloseable/try-with-resources or a java.lang.ref.Cleaner";
        }
    }

    /** JDK-011. */
    public static final class BoxedConstructor extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\bnew\\s+(Integer|Long|Double|Boolean|Byte|Short|Float|Character)\\s*\\(");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-011", "boxed-constructor",
                "new Integer/Long/Double/Boolean/... constructors (terminally deprecated since JDK 16, JEP 390)",
                Severity.P1, 0.05,
                "Replace with the valueOf factory (Integer.valueOf(x) and friends): identical semantics, cached for small values, and the constructors are marked for removal.",
                JdkRuleSupport.RECIPE_JAVA8_TO_21, JdkRuleSupport.JEP_390);

        public BoxedConstructor() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "new " + matcher.group(1) + "(...) is terminally deprecated (JEP 390, JDK 16) and will be removed — use " + matcher.group(1) + ".valueOf(...)";
        }
    }

    /** JDK-020. */
    public static final class ExitAndProcessApi extends AbstractRule {
        static final Pattern SYSTEM_EXIT = Pattern.compile("\\bSystem\\s*\\.\\s*exit\\s*\\(");
        static final Pattern EXEC = Pattern.compile("\\bRuntime\\s*\\.\\s*getRuntime\\s*\\(\\s*\\)\\s*\\.\\s*exec\\s*\\(");
        static final Pattern FINALIZATION = Pattern.compile("\\b(runFinalizersOnExit|runFinalization)\\s*\\(");
        static final Pattern ARRAY_LIKE = Pattern.compile("(\\[\\]|\\bnew\\s+String\\[\\]|^\\s*\\{|(?i:array|args|cmdarray|commandline|argv))");
        static final Pattern SPRING_EXIT = Pattern.compile("SpringApplication\\s*\\.\\s*exit\\s*\\(");
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-020", "exit-exec-finalizers",
                "System.exit in service code, Runtime.exec(String) (deprecated since JDK 18) and the removed runFinalizersOnExit / deprecated runFinalization",
                Severity.P1, 0.3,
                "Return SpringApplication.exit(ctx) from main (or throw from a runner) instead of System.exit so graceful shutdown, @PreDestroy and pool drain run; "
                        + "use ProcessBuilder(...).start() for commands; delete runFinalizersOnExit (compile error since JDK 11) and runFinalization (JEP 421).",
                null, JdkRuleSupport.JEP_421);

        public ExitAndProcessApi() {
            super(INFO, FileKind.JAVA);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = ctx.file().codeLines();
            for (int i = 0; i < lines.size(); i++) {
                String code = lines.get(i);
                Matcher exit = SYSTEM_EXIT.matcher(code);
                while (exit.find()) {
                    if (SPRING_EXIT.matcher(ctx.rawLine(i + 1)).find()) {
                        continue;
                    }
                    out.add(finding(ctx, i + 1,
                            "System.exit(" + (ctx.isTest() ? "in test code" : "in service code") + ") kills the JVM immediately: Spring Boot graceful shutdown (server.shutdown=graceful), "
                                    + "@PreDestroy callbacks and the HikariCP drain never run — return SpringApplication.exit(ctx) from main or throw from the runner", Severity.P1));
                }
                Matcher exec = EXEC.matcher(code);
                while (exec.find()) {
                    List<String> args = JdkRuleSupport.splitArguments(JdkRuleSupport.insideParentheses(code, exec.end() - 1));
                    String first = args.isEmpty() ? "" : args.get(0).trim();
                    if (!args.isEmpty() && ARRAY_LIKE.matcher(first).find()) {
                        continue;
                    }
                    out.add(finding(ctx, i + 1,
                            "Runtime.getRuntime().exec(" + (first.isEmpty() ? "\"…\"" : first) + ") uses a String overload deprecated since JDK 18: it splits the command with a tokenizer "
                                    + "(quoted arguments break) and throws a checked IOException — use new ProcessBuilder(command, args...).start()", Severity.P1));
                }
                Matcher finalization = FINALIZATION.matcher(code);
                while (finalization.find()) {
                    String method = finalization.group(1);
                    out.add(finding(ctx, i + 1, "runFinalizersOnExit".equals(method)
                            ? method + "(…) was removed in JDK 11 — compile error on JDK 21/25; delete the call (finalization is being removed, JEP 421)"
                            : method + "() is deprecated for removal (JEP 421, JDK 18): it forces finalization with no guarantee and prints a warning — delete the call",
                            Severity.P1));
                }
            }
            return out;
        }
    }

    static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new FinalizeOverride());
        rules.add(new BoxedConstructor());
        rules.add(new ExitAndProcessApi());
        return rules;
    }
}
