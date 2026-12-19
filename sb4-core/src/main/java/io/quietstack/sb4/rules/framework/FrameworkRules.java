package io.quietstack.sb4.rules.framework;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractJavaLineRule;
import io.quietstack.sb4.rules.Rule;

/** Spring Framework 7 and compiler-toolchain rules. */
public final class FrameworkRules {
    private FrameworkRules() {
    }

    static final String FRAMEWORK_7_GUIDE = "https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide";

    /** SB4-032: without -parameters, parameter-name discovery no longer works in Framework 7. */
    public static final class CompilerParametersFlag extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("@\\s*(RequestParam|PathVariable|RequestHeader|CookieValue)\\s*(\\(\\s*\\))?\\s+\\S");
        static final RuleInfo INFO = new RuleInfo("SB4-032", "compiler-parameters-flag",
                "@RequestParam/@PathVariable without explicit name and no -parameters compiler flag (parameter names are no longer discovered)",
                Category.FRAMEWORK, Severity.P0, 0.1,
                "Add <parameters>true</parameters> to maven-compiler-plugin (or inherit spring-boot-starter-parent); in Gradle apply the Spring Boot plugin or add -parameters to the JavaCompile options; or give every annotation an explicit name/value.",
                "org.openrewrite.maven.AddPluginConfiguration", FRAMEWORK_7_GUIDE);

        public CompilerParametersFlag() {
            super(INFO, PATTERN);
        }

        @Override
        protected boolean appliesTo(Rule.ScanContext ctx) {
            return !ctx.facts().compilerParametersEnabled();
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "@" + matcher.group(1) + " relies on parameter-name discovery without -parameters; Framework 7 removed LocalVariableTableParameterNameDiscoverer — set name= explicitly or enable <parameters>true</parameters>";
        }
    }

    /** SB4-033. */
    public static final class Framework7RemovedApi extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile(
                "\\b(Netty4ClientHttpRequestFactory|LocalVariableTableParameterNameDiscoverer|JmsTransactionManager)\\b"
                        + "|\\.setBufferRequestBody\\s*\\(|\\.setUseSuffixPatternMatch\\s*\\(|\\.setUseTrailingSlashMatch\\s*\\(");
        static final RuleInfo INFO = new RuleInfo("SB4-033", "framework7-removed-api",
                "Spring Framework 7 removed 6.x deprecations (Netty4ClientHttpRequestFactory, LocalVariableTableParameterNameDiscoverer, setUseSuffixPatternMatch, ...)",
                Category.FRAMEWORK, Severity.P0, 0.5,
                "Use the documented replacement: JdkClientHttpRequestFactory/ReactorClientHttpRequestFactory for Netty 4, explicit parameter names for the discoverer, PathPatternParser-based matching for the PathMatchConfigurer setters.",
                "org.openrewrite.java.spring.framework7.UpgradeSpringFramework_7_0", FRAMEWORK_7_GUIDE);

        public Framework7RemovedApi() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return matcher.group().replaceAll("\\s+", "") + " was removed in Spring Framework 7";
        }
    }

    public static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new CompilerParametersFlag());
        rules.add(new Framework7RemovedApi());
        return rules;
    }
}
