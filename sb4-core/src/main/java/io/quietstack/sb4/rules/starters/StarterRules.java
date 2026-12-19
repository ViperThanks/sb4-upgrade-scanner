package io.quietstack.sb4.rules.starters;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.inventory.BuildModel;
import io.quietstack.sb4.inventory.Dependency;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractJavaLineRule;
import io.quietstack.sb4.rules.AbstractBuildFileRule;
import io.quietstack.sb4.rules.Facts;
import io.quietstack.sb4.rules.Rule;

/** Starter renames/removals and the Boot 4 auto-configuration split. */
public final class StarterRules {
    private StarterRules() {
    }

    static final String BOOT_MIGRATION = "https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide";
    static final String RECIPE_STARTERS = "io.quietstack.sb4recipes.sb4-starters";

    /** SB4-001: spring-boot-starter-web → spring-boot-starter-webmvc. */
    public static final class StarterWebMvc extends AbstractBuildFileRule {
        static final RuleInfo INFO = new RuleInfo("SB4-001", "starter-web-mvc",
                "spring-boot-starter-web is renamed to spring-boot-starter-webmvc in Boot 4",
                Category.STARTERS, Severity.P1, 0.1,
                "Replace the artifactId with spring-boot-starter-webmvc (keep exclusions as they are).",
                RECIPE_STARTERS, BOOT_MIGRATION);

        public StarterWebMvc() {
            super(INFO);
        }

        @Override
        protected void onDependency(Dependency dependency, Rule.ScanContext ctx, List<Finding> out) {
            if ("org.springframework.boot".equals(dependency.groupId()) && "spring-boot-starter-web".equals(dependency.artifactId())) {
                out.add(finding(ctx, dependency.line(),
                        "spring-boot-starter-web is deprecated in Boot 4; the MVC starter is now spring-boot-starter-webmvc"
                                + (dependency.inProfile() ? " (declared in a profile)" : ""), Severity.P1));
            }
        }
    }

    /** SB4-002: spring-boot-starter-json → spring-boot-starter-jackson. */
    public static final class StarterJsonJackson extends AbstractBuildFileRule {
        static final RuleInfo INFO = new RuleInfo("SB4-002", "starter-json-jackson",
                "spring-boot-starter-json is renamed to spring-boot-starter-jackson (Jackson 3) in Boot 4",
                Category.STARTERS, Severity.P1, 0.1,
                "Replace the artifactId with spring-boot-starter-jackson; it brings Jackson 3 (tools.jackson.*).",
                RECIPE_STARTERS, BOOT_MIGRATION);

        public StarterJsonJackson() {
            super(INFO);
        }

        @Override
        protected void onDependency(Dependency dependency, Rule.ScanContext ctx, List<Finding> out) {
            if ("org.springframework.boot".equals(dependency.groupId()) && "spring-boot-starter-json".equals(dependency.artifactId())) {
                out.add(finding(ctx, dependency.line(),
                        "spring-boot-starter-json is deprecated in Boot 4; the Jackson starter is now spring-boot-starter-jackson",
                        Severity.P1));
            }
        }
    }

    /** SB4-003: spring-boot-starter-undertow is removed (Undertow is no longer supported). */
    public static final class StarterUndertowRemoved extends AbstractBuildFileRule {
        static final RuleInfo INFO = new RuleInfo("SB4-003", "starter-undertow-removed",
                "spring-boot-starter-undertow was removed: Boot 4 does not support Undertow",
                Category.STARTERS, Severity.P0, 0.3,
                "Remove the Undertow starter and the Tomcat exclusion; stay on Tomcat (or move to Jetty). Delete Undertow*Customizer classes.",
                RECIPE_STARTERS, BOOT_MIGRATION);

        public StarterUndertowRemoved() {
            super(INFO);
        }

        @Override
        protected void onDependency(Dependency dependency, Rule.ScanContext ctx, List<Finding> out) {
            if ("spring-boot-starter-undertow".equals(dependency.artifactId())) {
                BuildModel model = ctx.facts().buildFile(ctx.file().relativePath());
                String tail = dependency.inProfile()
                        ? " (profile); the dependency no longer resolves, so any build activating this profile fails"
                        : model != null && model.isGradle()
                                ? "; the dependency no longer resolves, so the Gradle build fails on the first dependency refresh"
                                : "; the dependency no longer resolves, so the build fails";
                out.add(finding(ctx, dependency.line(), "spring-boot-starter-undertow does not exist in Boot 4" + tail, Severity.P0));
            }
        }
    }

    /** SB4-004: spring-boot-starter-hateoas is removed. */
    public static final class StarterHateoasRemoved extends AbstractBuildFileRule {
        static final RuleInfo INFO = new RuleInfo("SB4-004", "starter-hateoas-removed",
                "spring-boot-starter-hateoas was removed in Boot 4 (Spring HATEOAS is no longer a starter)",
                Category.STARTERS, Severity.P0, 0.3,
                "Remove the starter and depend on org.springframework.hateoas:spring-hateoas directly, or migrate to Spring HATEOAS 3 / remove hypermedia usage.",
                RECIPE_STARTERS, BOOT_MIGRATION);

        public StarterHateoasRemoved() {
            super(INFO);
        }

        @Override
        protected void onDependency(Dependency dependency, Rule.ScanContext ctx, List<Finding> out) {
            if ("spring-boot-starter-hateoas".equals(dependency.artifactId())) {
                out.add(finding(ctx, dependency.line(), "spring-boot-starter-hateoas does not exist in Boot 4", Severity.P0));
            }
        }
    }

    /** SB4-006: actuator health / metrics classes moved into dedicated modules. */
    public static final class ActuatorPackageSplit extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("import\\s+(org\\.springframework\\.boot\\.actuate\\.(?:health|metrics)(?:\\.[\\w.]+)?);");
        static final RuleInfo INFO = new RuleInfo("SB4-006", "actuator-package-split",
                "Actuator health and metrics types moved to org.springframework.boot.health / org.springframework.boot.micrometer",
                Category.STARTERS, Severity.P2, 0.05,
                "Re-target the import to the Boot 4 package and add the matching module (spring-boot-health, spring-boot-micrometer); UpgradeSpringBoot_4_0 does most of it.",
                "org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0", BOOT_MIGRATION);

        public ActuatorPackageSplit() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String imported = matcher.group(1);
            for (Map.Entry<String, String> move : Facts.ACTUATOR_PACKAGE_MOVES.entrySet()) {
                if (imported.startsWith(move.getKey())) {
                    return "Import of " + imported + " moved to " + move.getValue() + imported.substring(move.getKey().length());
                }
            }
            return "Actuator package " + imported + " was split into a dedicated Boot 4 module";
        }
    }

    /** SB4-007: direct imports of auto-configuration classes whose package moved. */
    public static final class AutoconfigureSplitImports extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("import\\s+(org\\.springframework\\.boot\\.autoconfigure\\.[\\w.]+);");
        static final RuleInfo INFO = new RuleInfo("SB4-007", "autoconfigure-split-imports",
                "Auto-configuration classes moved from spring-boot-autoconfigure into per-technology modules",
                Category.STARTERS, Severity.P1, 0.05,
                "Re-target the import to the module package (org.springframework.boot.<tech>.autoconfigure) and depend on spring-boot-<tech> instead of spring-boot-autoconfigure.",
                "org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0", BOOT_MIGRATION);

        public AutoconfigureSplitImports() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String imported = matcher.group(1);
            for (Map.Entry<String, String> move : Facts.AUTOCONFIGURE_PACKAGE_MOVES.entrySet()) {
                if (imported.startsWith(move.getKey())) {
                    return "Import of " + imported + " moved to " + move.getValue() + imported.substring(move.getKey().length());
                }
            }
            return null; // root-package types (SpringBootApplication, condition.*, ...) keep their package
        }
    }

    /** SB4-034: a direct dependency on the monolithic spring-boot-autoconfigure jar. */
    public static final class DirectAutoconfigureDependency extends AbstractBuildFileRule {
        static final RuleInfo INFO = new RuleInfo("SB4-034", "direct-autoconfigure-dependency",
                "Direct dependency on spring-boot-autoconfigure (auto-configuration was split into per-technology modules)",
                Category.STARTERS, Severity.P1, 0.3,
                "Depend on the specific spring-boot-<tech> module(s) you use (spring-boot-jackson, spring-boot-jdbc, ...) instead of spring-boot-autoconfigure.",
                "org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0", BOOT_MIGRATION);

        public DirectAutoconfigureDependency() {
            super(INFO);
        }

        @Override
        protected void onDependency(Dependency dependency, Rule.ScanContext ctx, List<Finding> out) {
            if ("org.springframework.boot".equals(dependency.groupId()) && "spring-boot-autoconfigure".equals(dependency.artifactId())) {
                out.add(finding(ctx, dependency.line(),
                        "spring-boot-autoconfigure is no longer a monolithic jar in Boot 4; declare the specific spring-boot-<tech> module",
                        Severity.P1));
            }
        }
    }

    public static List<io.quietstack.sb4.rules.Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new StarterWebMvc());
        rules.add(new StarterJsonJackson());
        rules.add(new StarterUndertowRemoved());
        rules.add(new StarterHateoasRemoved());
        rules.add(new ActuatorPackageSplit());
        rules.add(new AutoconfigureSplitImports());
        rules.add(new DirectAutoconfigureDependency());
        return rules;
    }
}
