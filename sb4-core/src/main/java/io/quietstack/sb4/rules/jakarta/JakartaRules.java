package io.quietstack.sb4.rules.jakarta;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractJavaLineRule;
import io.quietstack.sb4.rules.Rule;

/** Jakarta EE 11 baseline: Java EE javax.* remnants that Boot 3 already rejected and Boot 4 cannot revive. */
public final class JakartaRules {
    private JakartaRules() {
    }

    static final Pattern PATTERN = Pattern.compile(
            "import\\s+(javax\\.(?:servlet|validation|persistence|xml\\.bind|transaction|ejb|jms|mail|ws\\.rs|json|enterprise|inject)\\.[\\w.]+"
                    + "|javax\\.annotation\\.(?:PostConstruct|PreDestroy|Resource|ManagedBean|Priority|Generated))\\s*;");

    /** SB4-024. */
    public static final class JavaxRemnants extends AbstractJavaLineRule {
        static final RuleInfo INFO = new RuleInfo("SB4-024", "javax-remnants",
                "Java EE javax.* imports have no place on the Jakarta EE 11 classpath", Category.JAKARTA, Severity.P1, 0.1,
                "Move to the jakarta.* equivalent (jakarta.servlet, jakarta.validation, jakarta.persistence, jakarta.annotation); if the file compiles today it is dead code — delete it.",
                "org.openrewrite.java.migrate.jakarta.JakartaEE10", "https://jakarta.ee/specifications/11/");

        public JavaxRemnants() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String imported = matcher.group(1);
            return "Java EE import " + imported + " — switch to jakarta." + imported.substring("javax.".length()) + " (Jakarta EE 11 baseline)";
        }
    }

    public static List<Rule> all() {
        return List.of(new JavaxRemnants());
    }
}
