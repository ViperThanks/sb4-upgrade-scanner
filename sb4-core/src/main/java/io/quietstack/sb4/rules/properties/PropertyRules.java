package io.quietstack.sb4.rules.properties;

import java.util.List;

import io.quietstack.sb4.inventory.ConfigEntry;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractConfigRule;
import io.quietstack.sb4.rules.Facts;
import io.quietstack.sb4.rules.Rule;

/** Spring Boot 4 moved / removed configuration keys. */
public final class PropertyRules {
    private PropertyRules() {
    }

    /** SB4-027. */
    public static final class MovedProperties extends AbstractConfigRule {
        static final RuleInfo INFO = new RuleInfo("SB4-027", "boot4-moved-properties",
                "Spring Boot 4 moved or removed this configuration key",
                Category.PROPERTIES, Severity.P1, 0.05,
                "Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.",
                "io.quietstack.sb4recipes.sb4-properties", "https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide");

        public MovedProperties() {
            super(INFO);
        }

        @Override
        protected void onEntry(ConfigEntry entry, Rule.ScanContext ctx, List<Finding> out) {
            String replacement = Facts.movedProperty(entry.key());
            if (replacement == null) {
                return;
            }
            String message = replacement.isEmpty()
                    ? "Property " + entry.key() + " was removed in Boot 4 (no replacement)"
                    : "Property " + entry.key() + " moved to " + replacement + " in Boot 4 (silently ignored at the old key)";
            out.add(finding(ctx, entry.line(), message, Severity.P1));
        }
    }

    public static List<Rule> all() {
        return List.of(new MovedProperties());
    }
}
