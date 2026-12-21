package io.quietstack.sb4.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.rules.framework.FrameworkRules;
import io.quietstack.sb4.rules.jackson.JacksonRules;
import io.quietstack.sb4.rules.jakarta.JakartaRules;
import io.quietstack.sb4.rules.jdk.JdkRules;
import io.quietstack.sb4.rules.persistence.PersistenceRules;
import io.quietstack.sb4.rules.properties.PropertyRules;
import io.quietstack.sb4.rules.security.SecurityRules;
import io.quietstack.sb4.rules.starters.StarterRules;
import io.quietstack.sb4.rules.testing.TestingRules;
import io.quietstack.sb4.rules.transactions.TransactionRules;
import io.quietstack.sb4.rules.vt.VirtualThreadRules;

/** Every rule the scanner knows, in a fixed order with unique ids. */
public final class RuleCatalog {
    private static final List<Rule> ALL = build();

    private RuleCatalog() {
    }

    private static List<Rule> build() {
        List<Rule> rules = new ArrayList<>();
        rules.addAll(StarterRules.all());
        rules.addAll(JacksonRules.all());
        rules.addAll(TestingRules.all());
        rules.addAll(SecurityRules.all());
        rules.addAll(JakartaRules.all());
        rules.addAll(PersistenceRules.all());
        rules.addAll(PropertyRules.all());
        rules.addAll(VirtualThreadRules.all());
        rules.addAll(FrameworkRules.all());
        rules.addAll(TransactionRules.all());
        rules.addAll(JdkRules.all());
        rules.sort(Comparator.comparing(Rule::id));
        Set<String> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (Rule rule : rules) {
            RuleInfo info = rule.info();
            if (!ids.add(info.id())) {
                throw new IllegalStateException("Duplicate rule id " + info.id());
            }
            if (!names.add(info.name())) {
                throw new IllegalStateException("Duplicate rule name " + info.name());
            }
            if (rule.targets().isEmpty()) {
                throw new IllegalStateException("Rule " + info.id() + " has no target file kinds");
            }
        }
        return Collections.unmodifiableList(rules);
    }

    public static List<Rule> all() {
        return ALL;
    }

    /** Rules of one scan profile, in catalog order. */
    public static List<Rule> all(io.quietstack.sb4.model.ScanProfile profile) {
        List<Rule> selected = new ArrayList<>();
        for (Rule rule : ALL) {
            if (profile.accepts(rule.id())) {
                selected.add(rule);
            }
        }
        return List.copyOf(selected);
    }

    public static Rule byId(String id) {
        for (Rule rule : ALL) {
            if (rule.id().equals(id)) {
                return rule;
            }
        }
        return null;
    }

    public static int size() {
        return ALL.size();
    }

    /** Rule ids grouped by category, preserving catalog order. */
    public static Map<io.quietstack.sb4.model.Category, List<RuleInfo>> byCategory() {
        return byCategory(ALL);
    }

    public static Map<io.quietstack.sb4.model.Category, List<RuleInfo>> byCategory(List<Rule> rules) {
        Map<io.quietstack.sb4.model.Category, List<RuleInfo>> grouped = new LinkedHashMap<>();
        for (Rule rule : rules) {
            grouped.computeIfAbsent(rule.info().category(), c -> new ArrayList<>()).add(rule.info());
        }
        return grouped;
    }

    /** Markdown table used by the README (kept in sync by a test) and by {@code sb4scan rules --format md}. */
    public static String markdownTable() {
        return markdownTable(ALL);
    }

    public static String markdownTable(List<Rule> rules) {
        StringBuilder sb = new StringBuilder();
        sb.append("| ID | Rule | Category | Default | h/finding | Detects | Automation |\n");
        sb.append("|---|---|---|---|---|---|---|\n");
        for (Rule rule : rules) {
            RuleInfo info = rule.info();
            String recipe = info.recipe() == null ? "manual" : "`" + info.recipe().substring(info.recipe().lastIndexOf('.') + 1) + "`";
            sb.append("| ").append(info.id())
                    .append(" | `").append(info.name()).append("`")
                    .append(" | ").append(info.category().id())
                    .append(" | ").append(info.defaultSeverity())
                    .append(" | ").append(info.unitHours())
                    .append(" | ").append(info.title())
                    .append(" | ").append(recipe)
                    .append(" |\n");
        }
        return sb.toString();
    }
}
