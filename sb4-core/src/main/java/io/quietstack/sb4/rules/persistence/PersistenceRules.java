package io.quietstack.sb4.rules.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.inventory.ConfigEntry;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractConfigRule;
import io.quietstack.sb4.rules.AbstractJavaLineRule;
import io.quietstack.sb4.rules.Facts;
import io.quietstack.sb4.rules.Rule;

/** Hibernate ORM 7 / JPA rules. */
public final class PersistenceRules {
    private PersistenceRules() {
    }

    static final String HIBERNATE_MIGRATION = "https://hibernate.org/orm/documentation/";
    static final String RECIPE_HIBERNATE = "io.quietstack.sb4recipes.sb4-hibernate-7";

    /** SB4-025. */
    public static final class Hibernate7RemovedApi extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile(
                "(\\.doReturningWork\\s*\\(|\\.doWork\\s*\\(|\\bResultTransformer\\b|\\borg\\.hibernate\\.Criteria\\b"
                        + "|@Type\\s*\\(\\s*type\\s*=|org\\.hibernate\\.dialect\\.\\w*(?:57|10|95|42|9|8)\\w*Dialect\\b"
                        + "|com\\.vladmihalcea\\.)");
        static final RuleInfo INFO = new RuleInfo("SB4-025", "hibernate7-removed-api",
                "Hibernate ORM 7 removed Session.doWork(), ResultTransformer, org.hibernate.Criteria, @Type(\"...\") and versioned dialects",
                Category.PERSISTENCE, Severity.P1, 0.8,
                "Use JPA 3.2 / Hibernate 6+ APIs: TupleTransformer + ResultListTransformer, @JdbcTypeCode(SqlTypes.JSON) for JSON columns, @Type(MyType.class) with a typed class, and remove explicit dialects.",
                RECIPE_HIBERNATE, HIBERNATE_MIGRATION);

        public Hibernate7RemovedApi() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String hit = matcher.group(1);
            if (hit.startsWith(".doWork") || hit.startsWith(".doReturningWork")) {
                return hit.trim() + " was removed in Hibernate 7; use Session.doReturningWork/jdbc work via Hibernate 6+ alternatives or JdbcTemplate";
            }
            if (hit.contains("Dialect")) {
                return "Versioned dialect " + hit + " was removed in Hibernate 7; drop the dialect and let Hibernate detect it";
            }
            return hit + " was removed in Hibernate ORM 7";
        }
    }

    /** SB4-026. */
    public static final class JpaDeprecatedProperties extends AbstractConfigRule {
        static final RuleInfo INFO = new RuleInfo("SB4-026", "jpa-deprecated-properties",
                "Hibernate/JPA properties that no longer exist or no longer have an effect",
                Category.PERSISTENCE, Severity.P2, 0.1,
                "Delete the property: Hibernate 7 detects the dialect itself and the generator-mapping/JTA keys are ignored.",
                RECIPE_HIBERNATE, HIBERNATE_MIGRATION);

        public JpaDeprecatedProperties() {
            super(INFO);
        }

        @Override
        protected void onEntry(ConfigEntry entry, Rule.ScanContext ctx, List<Finding> out) {
            if (Facts.DEPRECATED_JPA_PROPERTIES.contains(entry.key())) {
                out.add(finding(ctx, entry.line(), "Property " + entry.key() + "=" + entry.value() + " has no effect with Hibernate 7; remove it", Severity.P2));
            }
        }
    }

    public static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new Hibernate7RemovedApi());
        rules.add(new JpaDeprecatedProperties());
        return rules;
    }
}
