package io.quietstack.sb4.rules.jackson;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.AbstractJavaLineRule;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.Facts;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.source.FileKind;

/**
 * Jackson 3 rules. Boot 4 ships Jackson 3 ({@code tools.jackson.*}) by default; Jackson 2 code only keeps
 * compiling when {@code com.fasterxml.jackson.core:jackson-databind} is declared explicitly, which is why the
 * Jackson 2 rules narrow P0 to P1 in that case.
 */
public final class JacksonRules {
    private JacksonRules() {
    }

    static final String JACKSON_3_GUIDE = "https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes";
    static final String FRAMEWORK_7_GUIDE = "https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide";
    static final String RECIPE_JACKSON = "io.quietstack.sb4recipes.sb4-jackson-3";

    static boolean jackson2ExplicitlyPresent(Rule.ScanContext ctx) {
        return ctx.facts().hasDependency("com.fasterxml.jackson.core", "jackson-databind");
    }

    static Severity jackson2Severity(Rule.ScanContext ctx, Severity whenAbsent) {
        return jackson2ExplicitlyPresent(ctx) ? Severity.P1 : whenAbsent;
    }

    static boolean isImportLine(String codeLine) {
        return codeLine.trim().startsWith("import ");
    }

    /** SB4-008: imports of Jackson 2 packages that moved or vanished in Jackson 3. */
    public static final class Jackson2Imports extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile(
                "import\\s+(com\\.fasterxml\\.jackson\\.(?:databind|core|datatype|dataformat|module|jaxrs|jdk8)(?:\\.[\\w.]+)?)\\s*;");
        static final RuleInfo INFO = new RuleInfo("SB4-008", "jackson2-imports",
                "Jackson 2 imports (com.fasterxml.jackson.databind/core/datatype) do not exist in Jackson 3",
                Category.JACKSON, Severity.P0, 0.05,
                "Move the import to tools.jackson.* (annotations stay in com.fasterxml.jackson.annotation). java.time types are built into tools.jackson.databind; drop jackson-datatype-jsr310.",
                RECIPE_JACKSON, JACKSON_3_GUIDE);

        public Jackson2Imports() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            String imported = matcher.group(1);
            for (Map.Entry<String, String> move : Facts.JACKSON_PACKAGE_MOVES.entrySet()) {
                if (imported.startsWith(move.getKey())) {
                    String target = move.getValue().isEmpty()
                            ? "is built into tools.jackson.databind (no separate module)"
                            : "moved to " + move.getValue() + imported.substring(move.getKey().length());
                    return "Jackson 2 import " + imported + " " + target;
                }
            }
            return "Jackson 2 import " + imported + " has no Jackson 3 counterpart at this path";
        }

        @Override
        protected Severity severity(Rule.ScanContext ctx) {
            return jackson2Severity(ctx, Severity.P0);
        }
    }

    /** SB4-009: new ObjectMapper() — Jackson 3 mappers are immutable and built through JsonMapper.builder(). */
    public static final class Jackson2ObjectMapperConstruction extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\bnew\\s+ObjectMapper\\s*\\(");
        static final RuleInfo INFO = new RuleInfo("SB4-009", "jackson2-object-mapper-construction",
                "new ObjectMapper() is not available in Jackson 3 (ObjectMapper is immutable; build a JsonMapper)",
                Category.JACKSON, Severity.P0, 0.3,
                "Use JsonMapper.builder().build() (or JsonMapper.mapper() for defaults) and inject the Spring-managed JsonMapper instead of constructing one.",
                RECIPE_JACKSON, JACKSON_3_GUIDE);

        public Jackson2ObjectMapperConstruction() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "new ObjectMapper(): in Jackson 3 the mapper is immutable and constructed via JsonMapper.builder()";
        }

        @Override
        protected Severity severity(Rule.ScanContext ctx) {
            return jackson2Severity(ctx, Severity.P0);
        }
    }

    /** SB4-010: Spring's Jackson 2 bridge types and ObjectMapper beans. */
    public static final class Jackson2SpringTypes extends AbstractRule {
        static final Pattern TYPES = Pattern.compile(
                "\\b(Jackson2ObjectMapperBuilderCustomizer|Jackson2ObjectMapperBuilder|MappingJackson2XmlHttpMessageConverter|MappingJackson2HttpMessageConverter|Jackson2ObjectMapperFactoryBean)\\b");
        static final Pattern OBJECT_MAPPER_BEAN = Pattern.compile("^\\s*(?:public\\s+)?ObjectMapper\\s+(\\w+)\\s*\\(");
        static final RuleInfo INFO = new RuleInfo("SB4-010", "jackson2-spring-types",
                "Spring's Jackson 2 integration types are deprecated in Framework 7; expose a JsonMapper instead",
                Category.JACKSON, Severity.P1, 0.4,
                "Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).",
                RECIPE_JACKSON, FRAMEWORK_7_GUIDE);

        public Jackson2SpringTypes() {
            super(INFO, FileKind.JAVA);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = ctx.file().codeLines();
            boolean beanAnnotationPending = false;
            for (int i = 0; i < lines.size(); i++) {
                String code = lines.get(i);
                Matcher types = TYPES.matcher(code);
                while (types.find()) {
                    out.add(finding(ctx, i + 1,
                            types.group(1) + " is Jackson 2-only in Spring Framework 7; use the Jackson 3 counterpart (JsonMapper / JacksonJsonHttpMessageConverter)",
                            Severity.P1));
                }
                String trimmed = code.trim();
                if (trimmed.startsWith("@Bean")) {
                    beanAnnotationPending = true;
                } else if (!trimmed.isEmpty()) {
                    Matcher bean = OBJECT_MAPPER_BEAN.matcher(code);
                    if (beanAnnotationPending && bean.find()) {
                        out.add(finding(ctx, i + 1,
                                "@Bean method '" + bean.group(1) + "' returns a Jackson 2 ObjectMapper; Boot 4 expects a tools.jackson.databind.json.JsonMapper bean",
                                Severity.P1));
                    }
                    if (!trimmed.startsWith("@")) {
                        beanAnnotationPending = false;
                    }
                }
            }
            return out;
        }
    }

    /** SB4-011: explicit JavaTimeModule registration — java.time is built into Jackson 3 databind. */
    public static final class Jackson2JavaTimeModule extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\bJavaTimeModule\\b");
        static final RuleInfo INFO = new RuleInfo("SB4-011", "jackson2-javatime-module",
                "Explicit JavaTimeModule registration is gone in Jackson 3 (java.time support is built-in)",
                Category.JACKSON, Severity.P1, 0.3,
                "Delete the registerModule(new JavaTimeModule()) call and the com.fasterxml.jackson.datatype:jackson-datatype-jsr310 dependency; register only third-party modules through JsonMapper.builder().",
                RECIPE_JACKSON, JACKSON_3_GUIDE);

        public Jackson2JavaTimeModule() {
            super(INFO, PATTERN);
        }

        @Override
        protected boolean lineApplies(String codeLine) {
            return !isImportLine(codeLine);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return "JavaTimeModule is unnecessary in Jackson 3: java.time (de)serialization lives in tools.jackson.databind";
        }

        @Override
        protected Severity severity(Rule.ScanContext ctx) {
            return jackson2Severity(ctx, Severity.P1);
        }
    }

    /** SB4-012: Jackson 3 sorts properties alphabetically by default — contracts relying on declaration order change. */
    public static final class Jackson3PropertyOrdering extends AbstractRule {
        static final RuleInfo INFO = new RuleInfo("SB4-012", "jackson3-property-ordering",
                "Jackson 3 sorts serialized properties alphabetically by default (Jackson 2 kept declaration order)",
                Category.JACKSON, Severity.P1, 0.5,
                "Add golden-file JSON contract tests for public DTOs, pin the order with @JsonPropertyOrder, or set spring.jackson.mapper.sort-properties-alphabetically=false during the transition.",
                null, JACKSON_3_GUIDE);

        public Jackson3PropertyOrdering() {
            super(INFO, FileKind.YAML, FileKind.PROPERTIES, FileKind.POM, FileKind.GRADLE_BUILD);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            if (!ctx.facts().usesJackson() || ctx.facts().configEntry(Facts.SORT_PROPERTIES_KEY).isPresent()) {
                return List.of();
            }
            String anchor = ctx.facts().configFileForProjectFindings();
            if (anchor == null || !anchor.equals(ctx.file().relativePath())) {
                return List.of();
            }
            return List.of(finding(ctx, 1,
                    "No explicit " + Facts.SORT_PROPERTIES_KEY + ": Jackson 3 serializes properties alphabetically (Jackson 2 kept declaration order); verify JSON contracts or pin the order",
                    Severity.P1));
        }
    }

    /** SB4-013: mutating an ObjectMapper after construction — Jackson 3 mappers are immutable. */
    public static final class Jackson3MutableMapper extends AbstractRule {
        static final Pattern DECLARATION = Pattern.compile("\\bObjectMapper\\s+(\\w+)\\s*[=;)]");
        static final String MUTATORS = "configure|registerModule|enable|disable|setSerializationInclusion|setPropertyNamingStrategy|setTimeZone|setDefaultVisibility|setFilterProvider|setAnnotationIntrospector|setNodeFactory|setInjectableValues|setSerializerFactory|setSerializerProvider|setSubtypeResolver|setConfig";
        static final RuleInfo INFO = new RuleInfo("SB4-013", "jackson3-mutable-mapper",
                "ObjectMapper is immutable in Jackson 3: configure(), registerModule(), enable(), ... moved to the builder",
                Category.JACKSON, Severity.P1, 0.3,
                "Move every configuration call to JsonMapper.builder() (enable/disable/addModule/...) and build the mapper once; inject the resulting JsonMapper.",
                RECIPE_JACKSON, JACKSON_3_GUIDE);

        public Jackson3MutableMapper() {
            super(INFO, FileKind.JAVA);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<String> lines = ctx.file().codeLines();
            Set<String> names = new HashSet<>();
            for (String code : lines) {
                Matcher declaration = DECLARATION.matcher(code);
                while (declaration.find()) {
                    names.add(declaration.group(1));
                }
            }
            if (names.isEmpty()) {
                return List.of();
            }
            Pattern mutator = Pattern.compile("\\b(" + String.join("|", names) + ")\\s*\\.\\s*(" + MUTATORS + ")\\s*\\(");
            List<Finding> out = new ArrayList<>();
            for (int i = 0; i < lines.size(); i++) {
                Matcher matcher = mutator.matcher(lines.get(i));
                while (matcher.find()) {
                    out.add(finding(ctx, i + 1,
                            "ObjectMapper." + matcher.group(2) + "() no longer exists in Jackson 3 (the mapper is immutable); configure through JsonMapper.builder()",
                            Severity.P1));
                }
            }
            return out;
        }
    }

    /** SB4-014: JsonProcessingException / JsonMappingException are checked Jackson 2 exceptions. */
    public static final class Jackson2CheckedException extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile("\\b(JsonProcessingException|JsonMappingException)\\b");
        static final RuleInfo INFO = new RuleInfo("SB4-014", "jackson2-checked-exception",
                "JsonProcessingException / JsonMappingException are gone: Jackson 3 throws unchecked JacksonException",
                Category.JACKSON, Severity.P1, 0.3,
                "Remove throws clauses and catch blocks for the checked exceptions (or catch tools.jackson.core.JacksonException); re-read methods that relied on the checked exception for control flow.",
                RECIPE_JACKSON, JACKSON_3_GUIDE);

        public Jackson2CheckedException() {
            super(INFO, PATTERN);
        }

        @Override
        protected boolean lineApplies(String codeLine) {
            return !isImportLine(codeLine);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return matcher.group(1) + " is a checked Jackson 2 exception; Jackson 3 throws unchecked tools.jackson.core.JacksonException";
        }

        @Override
        protected Severity severity(Rule.ScanContext ctx) {
            return jackson2Severity(ctx, Severity.P1);
        }
    }

    /** SB4-035: enum (de)serialization features moved from Serialization/DeserializationFeature to EnumFeature. */
    public static final class Jackson3EnumFeatures extends AbstractJavaLineRule {
        static final Pattern PATTERN = Pattern.compile(
                "\\b(?:SerializationFeature\\s*\\.\\s*WRITE_ENUMS_USING_(?:TO_STRING|INDEX)|DeserializationFeature\\s*\\.\\s*READ_(?:ENUMS_USING_TO_STRING|UNKNOWN_ENUM_VALUES_AS_NULL|UNKNOWN_ENUM_VALUES_USING_DEFAULT_VALUE))\\b");
        static final RuleInfo INFO = new RuleInfo("SB4-035", "jackson3-enum-features",
                "Enum (de)serialization feature constants moved to tools.jackson.databind.cfg.EnumFeature",
                Category.JACKSON, Severity.P0, 0.2,
                "Reference the constants on EnumFeature (JsonMapper.builder().enable(EnumFeature.WRITE_ENUMS_USING_TO_STRING)) and add enum round-trip tests.",
                RECIPE_JACKSON, JACKSON_3_GUIDE);

        public Jackson3EnumFeatures() {
            super(INFO, PATTERN);
        }

        @Override
        protected String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber) {
            return matcher.group().replaceAll("\\s+", "")
                    + " was removed from SerializationFeature/DeserializationFeature; use tools.jackson.databind.cfg.EnumFeature";
        }

        @Override
        protected Severity severity(Rule.ScanContext ctx) {
            return jackson2Severity(ctx, Severity.P0);
        }
    }

    public static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new Jackson2Imports());
        rules.add(new Jackson2ObjectMapperConstruction());
        rules.add(new Jackson2SpringTypes());
        rules.add(new Jackson2JavaTimeModule());
        rules.add(new Jackson3PropertyOrdering());
        rules.add(new Jackson3MutableMapper());
        rules.add(new Jackson2CheckedException());
        rules.add(new Jackson3EnumFeatures());
        return rules;
    }
}
