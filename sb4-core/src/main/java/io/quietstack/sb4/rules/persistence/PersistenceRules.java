package io.quietstack.sb4.rules.persistence;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.inventory.ConfigEntry;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractConfigRule;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.AbstractJavaLineRule;
import io.quietstack.sb4.rules.Facts;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.source.FileKind;
import io.quietstack.sb4.source.SourceFile;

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

    /**
     * SB4-037：JPA open-in-view 提示。默认 spring.jpa.open-in-view=true 会在整个视图渲染/序列化期间持有
     * EntityManager 与数据库连接；配置成 false 是把事务边界收回到 Service 层的低风险改动，因此按 P2 提示。
     * 独立于其他规则（配置文件问题，便于用户单独关闭）。
     */
    public static final class JpaOpenInView extends AbstractRule {
        static final String KEY = "spring.jpa.open-in-view";
        static final String OPEN_IN_VIEW_DOC = "https://docs.spring.io/spring-boot/how-to/data-access.html#howto.data-access.open-in-view";
        static final RuleInfo INFO = new RuleInfo("SB4-037", "jpa-open-in-view",
                "spring.jpa.open-in-view is not explicitly false (default true: EntityManager and JDBC connection stay open through view rendering)",
                Category.PERSISTENCE, Severity.P2, 0.1,
                "Set spring.jpa.open-in-view=false in application.yml/application.properties (open-in-view is a warning-level performance and connection-lifetime risk, "
                        + "not a compile error) and fetch lazy associations inside the service transaction with fetch joins or DTO projections.",
                null, OPEN_IN_VIEW_DOC);

        public JpaOpenInView() {
            super(INFO, FileKind.YAML, FileKind.PROPERTIES, FileKind.POM, FileKind.GRADLE_BUILD);
        }

        /** 每个项目只报一次：按 application 配置与依赖事实决定锚点文件和行号。 */
        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            if (!ctx.facts().hasArtifact("spring-boot-starter-data-jpa")) {
                return List.of();
            }
            List<SourceFile> applicationConfigs = applicationConfigs(ctx);
            List<ConfigEntry> explicit = new ArrayList<>();
            for (SourceFile config : applicationConfigs) {
                for (ConfigEntry entry : ctx.facts().configEntriesFor(config.relativePath())) {
                    if (KEY.equals(entry.key())) {
                        explicit.add(entry);
                    }
                }
            }
            // 任意 application 配置文件显式设为 false 即视为已配置（显式配置覆盖默认 true）
            for (ConfigEntry entry : explicit) {
                if (entry.value() != null && entry.value().trim().equalsIgnoreCase("false")) {
                    return List.of();
                }
            }
            String anchor;
            int line;
            String message;
            if (!explicit.isEmpty()) {
                ConfigEntry first = explicit.get(0);
                anchor = first.file();
                line = first.line();
                message = KEY + " is explicitly set to '" + first.value() + "' (or not false): open-in-view keeps the EntityManager and JDBC connection "
                        + "open through view rendering/serialization — set " + KEY + "=false";
            } else {
                SourceFile firstConfig = applicationConfigs.isEmpty() ? null : applicationConfigs.get(0);
                anchor = firstConfig != null ? firstConfig.relativePath() : fallbackAnchor(ctx);
                line = 1;
                message = "No explicit " + KEY + "=false: Spring Boot defaults to true and keeps the EntityManager and JDBC connection open through view "
                        + "rendering/serialization — set " + KEY + "=false in application.yml or application.properties";
            }
            if (anchor == null || !anchor.equals(ctx.file().relativePath())) {
                return List.of();
            }
            return List.of(finding(ctx, line, message, Severity.P2));
        }

        /** 仅 application*.yml|yaml|properties（含 profile 变体），按基础 application 文件优先排序。 */
        private static List<SourceFile> applicationConfigs(Rule.ScanContext ctx) {
            List<SourceFile> configs = new ArrayList<>();
            for (SourceFile file : ctx.project().files()) {
                if (file.kind().isConfig() && isApplicationConfig(file.relativePath())) {
                    configs.add(file);
                }
            }
            configs.sort(Comparator
                    .comparingInt((SourceFile file) -> applicationRank(file.relativePath()))
                    .thenComparing(SourceFile::relativePath));
            return configs;
        }

        /** 判断是否 application*.yml|yaml|properties（含 profile 变体）。 */
        private static boolean isApplicationConfig(String relativePath) {
            String name = relativePath.substring(relativePath.lastIndexOf('/') + 1).toLowerCase(java.util.Locale.ROOT);
            int dot = name.lastIndexOf('.');
            if (dot < 0) {
                return false;
            }
            String extension = name.substring(dot + 1);
            String stem = name.substring(0, dot);
            return (extension.equals("yml") || extension.equals("yaml") || extension.equals("properties"))
                    && (stem.equals("application") || stem.startsWith("application-"));
        }

        /** 基础 application.* 排在 profile 变体之前，保证缺失提示锚定在基础配置上。 */
        private static int applicationRank(String relativePath) {
            String name = relativePath.substring(relativePath.lastIndexOf('/') + 1).toLowerCase(java.util.Locale.ROOT);
            int dot = name.lastIndexOf('.');
            String stem = dot < 0 ? name : name.substring(0, dot);
            return stem.equals("application") ? 0 : 1;
        }

        /** 没有 application* 配置文件时把「缺失配置」提示挂到构建文件（POM/Gradle 脚本）上，而不是无关的 YAML。 */
        private static String fallbackAnchor(Rule.ScanContext ctx) {
            for (SourceFile file : ctx.project().files()) {
                if (file.kind() == FileKind.POM) {
                    return file.relativePath();
                }
            }
            for (SourceFile file : ctx.project().files()) {
                if (file.kind() == FileKind.GRADLE_BUILD && file.isGradleScript()) {
                    return file.relativePath();
                }
            }
            return ctx.facts().configFileForProjectFindings();
        }
    }

    public static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new Hibernate7RemovedApi());
        rules.add(new JpaDeprecatedProperties());
        rules.add(new JpaOpenInView());
        return rules;
    }
}
