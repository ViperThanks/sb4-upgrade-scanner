package io.quietstack.sb4.rules.jdk;

import java.util.ArrayList;
import java.util.List;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.source.FileKind;
import io.quietstack.sb4.source.PropertiesParser;

/**
 * Auto-configuration registration. Boot 2.7 introduced the {@code .imports} file and Boot 3.0 stopped
 * reading the {@code EnableAutoConfiguration} key from {@code spring.factories}: the classes listed there are
 * never loaded and nothing reports it, which is why this is the first trap of the JDK 8 → 25 funnel.
 */
public final class AutoConfigurationRules {
    static final String KEY = "org.springframework.boot.autoconfigure.EnableAutoConfiguration";
    static final String IMPORTS_FILE = "META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports";

    private AutoConfigurationRules() {
    }

    /** JDK-001. */
    public static final class SpringFactoriesAutoConfiguration extends AbstractRule {
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-001", "spring-factories-autoconfiguration",
                "META-INF/spring.factories still registers auto-configurations under EnableAutoConfiguration (silently dropped since Boot 3)",
                Severity.P0, 0.5,
                "Move every listed class to " + IMPORTS_FILE + " (one fully qualified name per line) and delete the "
                        + "EnableAutoConfiguration key from spring.factories. The other keys (ApplicationListener, EnvironmentPostProcessor, ...) stay.",
                JdkRuleSupport.RECIPE_BOOT3_UPGRADE, JdkRuleSupport.BOOT3_MIGRATION);

        public SpringFactoriesAutoConfiguration() {
            super(INFO, FileKind.SPRING_FACTORIES);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            for (PropertiesParser.Entry entry : PropertiesParser.parse(ctx.file().lines())) {
                if (!KEY.equals(entry.key().trim())) {
                    continue;
                }
                int classes = countClasses(entry.value());
                out.add(finding(ctx, entry.line(),
                        "spring.factories auto-configuration registration was removed in Boot 3.0 (deprecated since 2.7): the "
                                + classes + " class(es) listed here are never loaded, so their beans are silently missing at runtime — list them in "
                                + IMPORTS_FILE, Severity.P0));
            }
            return out;
        }

        static int countClasses(String value) {
            int count = 0;
            for (String token : value.split("[,;\\s]+")) {
                if (token.contains(".")) {
                    count++;
                }
            }
            return count;
        }
    }

    static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new SpringFactoriesAutoConfiguration());
        return rules;
    }
}
