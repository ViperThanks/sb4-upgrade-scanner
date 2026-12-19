package io.quietstack.sb4.rules.testing;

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

/** Testing rules: @MockBean/@SpyBean removal and narrowed test starter dependencies. */
public final class TestingRules {
    private TestingRules() {
    }

    static final String BOOT_MIGRATION = "https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide";
    static final String RECIPE_MOCKITO = "io.quietstack.sb4recipes.sb4-mockito-bean";

    static final Pattern ATTRIBUTE = Pattern.compile("@\\s*MockBean\\s*\\(([^)]*)\\)");

    /** SB4-015. */
    public static final class MockBeanRemoved extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("(?:@\\s*MockBean\\b|import\\s+org\\.springframework\\.boot\\.test\\.mock\\.mockito\\.MockBean\\s*;)");
        static final RuleInfo INFO = new RuleInfo("SB4-015", "mock-bean-removed",
                "@MockBean was removed in Spring Boot 4; use @MockitoBean", Category.TESTING, Severity.P0, 0.05,
                "Replace with @MockitoBean (org.springframework.test.context.bean.override.mockito). name= maps to @MockitoBean(name=...); answer=/reset= semantics differ — use @MockitoBean with Mockito answers or reset attributes.",
                RECIPE_MOCKITO, BOOT_MIGRATION);

        public MockBeanRemoved() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String base = "@MockBean was removed in Spring Boot 4; use @MockitoBean";
            Matcher attributes = ATTRIBUTE.matcher(ctx.rawLine(lineNumber));
            if (attributes.find() && !attributes.group(1).trim().isEmpty()) {
                return base + " (attributes '" + attributes.group(1).trim() + "' need manual mapping)";
            }
            return base;
        }
    }

    /** SB4-016. */
    public static final class SpyBeanRemoved extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("(?:@\\s*SpyBean\\b|import\\s+org\\.springframework\\.boot\\.test\\.mock\\.mockito\\.SpyBean\\s*;)");
        static final RuleInfo INFO = new RuleInfo("SB4-016", "spy-bean-removed",
                "@SpyBean was removed in Spring Boot 4; use @MockitoSpyBean", Category.TESTING, Severity.P0, 0.05,
                "Replace with @MockitoSpyBean (org.springframework.test.context.bean.override.mockito); it always wraps a real bean, so @SpyBean on types without a bean must become @SpyBean from Mockito.",
                RECIPE_MOCKITO, BOOT_MIGRATION);

        public SpyBeanRemoved() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "@SpyBean was removed in Spring Boot 4; use @MockitoSpyBean";
        }
    }

    /** SB4-005: JsonPath used in tests but not declared as a dependency. */
    public static final class TestJsonPathDependency extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile(
                "(?:import\\s+(?:static\\s+)?(?:com\\.jayway\\.jsonpath\\.[\\w.]+|org\\.springframework\\.test\\.web\\.servlet\\.result\\.MockMvcResultMatchers\\.jsonPath)\\s*;|\\bjsonPath\\s*\\()");
        static final RuleInfo INFO = new RuleInfo("SB4-005", "test-jsonpath-dependency",
                "JsonPath is used in tests but not declared; spring-boot-starter-test no longer brings com.jayway.jsonpath transitively",
                Category.TESTING, Severity.P1, 0.1,
                "Add com.jayway.jsonpath:json-path with test scope (or the Boot 4 test starter that carries it); AssertJ and Hamcrest are unaffected.",
                RECIPE_MOCKITO, BOOT_MIGRATION);

        public TestJsonPathDependency() {
            super(INFO, PATTERN);
        }

        @Override
        protected boolean appliesTo(Rule.ScanContext ctx) {
            return ctx.isTest() && !ctx.facts().hasArtifact("json-path");
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "JsonPath usage without an explicit com.jayway.jsonpath:json-path dependency (test scope)";
        }
    }

    public static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new MockBeanRemoved());
        rules.add(new SpyBeanRemoved());
        rules.add(new TestJsonPathDependency());
        return rules;
    }
}
