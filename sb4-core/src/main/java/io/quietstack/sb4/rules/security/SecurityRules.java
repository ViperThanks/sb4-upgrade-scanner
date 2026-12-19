package io.quietstack.sb4.rules.security;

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

/** Spring Security 7 rules: the and()-style DSL and several helpers were removed. */
public final class SecurityRules {
    private SecurityRules() {
    }

    static final String SECURITY_MIGRATION = "https://docs.spring.io/spring-security/reference/migration/index.html";
    static final String RECIPE_SECURITY = "io.quietstack.sb4recipes.sb4-security-7";

    static RuleInfo meta(String id, String name, String title, Severity severity, double hours, String remediation) {
        return new RuleInfo(id, name, title, Category.SECURITY, severity, hours, remediation, RECIPE_SECURITY, SECURITY_MIGRATION);
    }

    /** SB4-017. */
    public static final class AuthorizeRequests extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\.authorizeRequests\\s*\\(");
        static final RuleInfo INFO = meta("SB4-017", "security-authorize-requests",
                "authorizeRequests() was removed in Spring Security 7", Severity.P0, 0.4,
                "Use http.authorizeHttpRequests(a -> a.requestMatchers(...).authenticated()); the lambda DSL is the only DSL in 7.");

        public AuthorizeRequests() {
            super(INFO, PATTERN);
        }

        @Override
        protected boolean appliesTo(Rule.ScanContext ctx) {
            return ctx.securityContext();
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "authorizeRequests() no longer exists in Spring Security 7; use authorizeHttpRequests(...)";
        }
    }

    /** SB4-018. */
    public static final class AntMatchers extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\.(antMatchers|mvcMatchers|regexMatchers|antMatcher)\\s*\\(");
        static final RuleInfo INFO = meta("SB4-018", "security-ant-matchers",
                "antMatchers()/mvcMatchers()/regexMatchers() were removed in Spring Security 7", Severity.P0, 0.4,
                "Use requestMatchers(\"/path/**\") (PathPattern semantics) and re-test trailing slash and /api vs /api/** matching with a MockMvc matrix.");

        public AntMatchers() {
            super(INFO, PATTERN);
        }

        @Override
        protected boolean appliesTo(Rule.ScanContext ctx) {
            return ctx.securityContext();
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return matcher.group(1) + "() no longer exists in Spring Security 7; use requestMatchers(...)";
        }
    }

    /** SB4-019. */
    public static final class AndChaining extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\.and\\s*\\(\\s*\\)");
        static final RuleInfo INFO = meta("SB4-019", "security-and-chaining",
                "and() chaining was removed in Spring Security 7", Severity.P0, 0.4,
                "Split the chain: call each configurer on the HttpSecurity directly (http.csrf(c -> c.disable()).authorizeHttpRequests(...)); no and() in 7.");

        public AndChaining() {
            super(INFO, PATTERN);
        }

        @Override
        protected boolean appliesTo(Rule.ScanContext ctx) {
            return ctx.securityContext();
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "and() no longer exists in Spring Security 7; chain configurers directly on HttpSecurity";
        }
    }

    /** SB4-020. */
    public static final class ConfigurerAdapter extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\bWebSecurityConfigurerAdapter\\b");
        static final RuleInfo INFO = meta("SB4-020", "security-configurer-adapter",
                "WebSecurityConfigurerAdapter was removed in Spring Security 7", Severity.P0, 1.5,
                "Declare a SecurityFilterChain @Bean (HttpSecurity parameter) and a WebSecurityCustomizer bean for web.ignoring(); rewrite configure() bodies with the lambda DSL.");

        public ConfigurerAdapter() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "WebSecurityConfigurerAdapter no longer exists in Spring Security 7; migrate to SecurityFilterChain beans";
        }
    }

    /** SB4-021. */
    public static final class NoArgConfigurerChaining extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile(
                "\\b(csrf|formLogin|httpBasic|logout|exceptionHandling|sessionManagement|cors|anonymous|requestCache|headers|oauth2Login|oauth2Client|oauth2ResourceServer|rememberMe|saml2Login|x509|jee)\\(\\)\\s*\\.");
        static final RuleInfo INFO = meta("SB4-021", "security-noarg-configurer-chaining",
                "No-arg configurer methods (csrf(), formLogin(), httpBasic(), ...) were removed in Spring Security 7", Severity.P0, 0.4,
                "Use the Customizer overload: csrf(AbstractHttpConfigurer::disable), httpBasic(Customizer.withDefaults()), formLogin(c -> c.loginPage(\"/login\")).");

        public NoArgConfigurerChaining() {
            super(INFO, PATTERN);
        }

        @Override
        protected boolean appliesTo(Rule.ScanContext ctx) {
            return ctx.securityContext();
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return matcher.group(1) + "() (no-arg, for chaining) no longer exists in Spring Security 7; use "
                    + matcher.group(1) + "(Customizer), e.g. " + matcher.group(1) + "(Customizer.withDefaults())";
        }
    }

    /** SB4-022. */
    public static final class RemovedApi extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile(
                "(User\\.withDefaultPasswordEncoder\\s*\\(|ignoringAntMatchers\\s*\\(|\\bAnonymousAuthenticationFilter\\b)");
        static final RuleInfo INFO = meta("SB4-022", "security-removed-api",
                "User.withDefaultPasswordEncoder(), ignoringAntMatchers() and other 6.x deprecations were removed in Security 7",
                Severity.P0, 0.3,
                "Define a PasswordEncoder bean (BCrypt) and use User.withDefaultPasswordEncoder() nowhere; csrf(c -> c.ignoringRequestMatchers(...)) replaces ignoringAntMatchers().");

        public RemovedApi() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String hit = matcher.group(1);
            if (hit.startsWith("User.withDefaultPasswordEncoder")) {
                return "User.withDefaultPasswordEncoder() was removed in Spring Security 7; define a PasswordEncoder bean and encode passwords explicitly";
            }
            if (hit.startsWith("ignoringAntMatchers")) {
                return "ignoringAntMatchers() was removed in Spring Security 7; use csrf(c -> c.ignoringRequestMatchers(...))";
            }
            return hit + " is no longer public API in Spring Security 7";
        }
    }

    /** SB4-023. */
    public static final class DeprecatedMatcher extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\b(AntPathRequestMatcher|MvcRequestMatcher)\\b");
        static final RuleInfo INFO = meta("SB4-023", "security-deprecated-matcher",
                "AntPathRequestMatcher / MvcRequestMatcher are deprecated in Spring Security 7", Severity.P1, 0.3,
                "Use PathPatternRequestMatcher.withDefaults().matcher(\"/path/**\") (or requestMatchers in the DSL); constructor shapes differ so this is a manual edit.");

        public DeprecatedMatcher() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return matcher.group(1) + " is deprecated in Spring Security 7; migrate to PathPatternRequestMatcher";
        }
    }

    public static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new AuthorizeRequests());
        rules.add(new AntMatchers());
        rules.add(new AndChaining());
        rules.add(new ConfigurerAdapter());
        rules.add(new NoArgConfigurerChaining());
        rules.add(new RemovedApi());
        rules.add(new DeprecatedMatcher());
        return rules;
    }
}
