package io.quietstack.sb4.rules;

import org.junit.jupiter.api.Test;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.POM;
import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.file;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static io.quietstack.sb4.rules.RuleTestKit.pomWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JacksonRulesTest {

    // ---------- SB4-008 imports ----------
    @Test
    void jackson2Imports_areP0WithTargetPackages() {
        String source = """
                package demo;
                import com.fasterxml.jackson.databind.ObjectMapper;
                import com.fasterxml.jackson.core.JsonProcessingException;
                import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
                import com.fasterxml.jackson.annotation.JsonProperty;
                public class Sample {}
                """;
        List<Finding> findings = RuleTestKit.java("SB4-008", source);
        assertOnly(findings, "SB4-008", 3);
        assertEquals(List.of(2, 3, 4), lines(findings));
        assertEquals(Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("tools.jackson.databind.ObjectMapper"));
        assertTrue(findings.get(2).message().contains("built into tools.jackson.databind"));
    }

    @Test
    void jackson3AndAnnotationImports_areNotFlagged() {
        String source = """
                package demo;
                import tools.jackson.databind.ObjectMapper;
                import tools.jackson.databind.json.JsonMapper;
                import com.fasterxml.jackson.annotation.JsonProperty;
                public class Sample {}
                """;
        assertNone(RuleTestKit.java("SB4-008", source));
    }

    @Test
    void jackson2Imports_narrowToP1WhenJackson2IsExplicitlyDeclared() {
        String source = "package demo;\nimport com.fasterxml.jackson.databind.ObjectMapper;\npublic class Sample {}";
        List<Finding> findings = RuleTestKit.scan("SB4-008", file(RuleTestKit.MAIN_JAVA, source),
                file(POM, pomWith("com.fasterxml.jackson.core:jackson-databind")));
        assertOnly(findings, "SB4-008", 1);
        assertEquals(Severity.P1, findings.get(0).severity());
    }

    @Test
    void commentedImport_isNotFlagged() {
        String source = """
                package demo;
                // TODO: import com.fasterxml.jackson.databind.ObjectMapper after migration
                /* com.fasterxml.jackson.core.JsonProcessingException handled below */
                public class Sample { String doc = "com.fasterxml.jackson.databind.ObjectMapper"; }
                """;
        assertNone(RuleTestKit.java("SB4-008", source));
    }

    // ---------- SB4-009 new ObjectMapper() ----------
    @Test
    void newObjectMapper_isFlagged() {
        String source = """
                package demo;
                import tools.jackson.databind.ObjectMapper;
                public class Sample {
                    private final ObjectMapper mapper = new ObjectMapper();
                    private final ObjectMapper other = new ObjectMapper();
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-009", source);
        assertOnly(findings, "SB4-009", 2);
        assertEquals(List.of(4, 5), lines(findings));
    }

    @Test
    void jsonMapperBuilder_isNotFlagged() {
        String source = """
                package demo;
                import tools.jackson.databind.json.JsonMapper;
                public class Sample {
                    private final JsonMapper mapper = JsonMapper.builder().build();
                }
                """;
        assertNone(RuleTestKit.java("SB4-009", source));
    }

    // ---------- SB4-010 Spring bridge types ----------
    @Test
    void springJackson2TypesAndObjectMapperBean_areFlagged() {
        String source = """
                package demo;
                import com.fasterxml.jackson.databind.ObjectMapper;
                import org.springframework.http.converter.json.Jackson2ObjectMapperBuilderCustomizer;
                import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
                import org.springframework.context.annotation.Bean;
                public class Sample {
                    @Bean
                    public ObjectMapper objectMapper() { return null; }
                    @Bean
                    public MappingJackson2HttpMessageConverter converter(ObjectMapper mapper) { return new MappingJackson2HttpMessageConverter(mapper); }
                    @Bean
                    public String unrelated() { return ""; }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-010", source);
        // imports (3,4) + bean returns ObjectMapper (8) + MappingJackson2... return type (10) + constructor (10) = 5
        assertOnly(findings, "SB4-010", 5);
        assertEquals(List.of(3, 4, 8, 10, 10), lines(findings));
        assertTrue(findings.get(2).message().contains("@Bean method 'objectMapper'"));
    }

    @Test
    void jsonMapperBeanWithJackson3Types_isNotFlagged() {
        String source = """
                package demo;
                import tools.jackson.databind.json.JsonMapper;
                import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
                import org.springframework.context.annotation.Bean;
                public class Sample {
                    @Bean
                    public JsonMapper jsonMapper() { return JsonMapper.builder().build(); }
                    @Bean
                    public JacksonJsonHttpMessageConverter converter(JsonMapper mapper) { return new JacksonJsonHttpMessageConverter(mapper); }
                }
                """;
        assertNone(RuleTestKit.java("SB4-010", source));
    }

    // ---------- SB4-011 JavaTimeModule ----------
    @Test
    void javaTimeModuleUsage_isFlaggedButImportLineIsLeftToSB4008() {
        String source = """
                package demo;
                import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
                public class Sample {
                    void configure(Object mapper) {
                        mapper.registerModule(new JavaTimeModule());
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-011", source);
        assertOnly(findings, "SB4-011", 1);
        assertEquals(5, findings.get(0).line());
    }

    @Test
    void thirdPartyModule_isNotFlagged() {
        String source = """
                package demo;
                import tools.jackson.databind.json.JsonMapper;
                import com.example.CustomModule;
                public class Sample {
                    JsonMapper mapper() { return JsonMapper.builder().addModule(new CustomModule()).build(); }
                }
                """;
        assertNone(RuleTestKit.java("SB4-011", source));
    }

    // ---------- SB4-012 property ordering ----------
    @Test
    void jacksonUsageWithoutExplicitOrderingSetting_isFlaggedOnce() {
        String source = "package demo;\nimport tools.jackson.databind.ObjectMapper;\npublic class Sample {}";
        List<Finding> findings = RuleTestKit.scan("SB4-012", file(RuleTestKit.YAML, "spring:\n  application:\n    name: demo\n"),
                file(RuleTestKit.MAIN_JAVA, source));
        assertOnly(findings, "SB4-012", 1);
        assertEquals(Severity.P1, findings.get(0).severity());
        assertEquals(1, findings.get(0).line());
    }

    @Test
    void explicitOrderingSettingOrNoJackson_isNotFlagged() {
        String source = "package demo;\nimport tools.jackson.databind.ObjectMapper;\npublic class Sample {}";
        assertNone(RuleTestKit.scan("SB4-012", file(RuleTestKit.YAML,
                "spring:\n  jackson:\n    mapper:\n      sort-properties-alphabetically: false\n"), file(RuleTestKit.MAIN_JAVA, source)));
        assertNone(RuleTestKit.scan("SB4-012", file(RuleTestKit.YAML, "spring:\n  application:\n    name: demo\n"),
                file(RuleTestKit.MAIN_JAVA, "package demo;\npublic class Sample {}")));
    }

    // ---------- SB4-013 mutable mapper ----------
    @Test
    void mutatingConfigCallsOnObjectMapperVariables_areFlagged() {
        String source = """
                package demo;
                import com.fasterxml.jackson.databind.ObjectMapper;
                public class Sample {
                    private final ObjectMapper mapper = new ObjectMapper();
                    private ObjectMapper other;
                    void configure() {
                        mapper.registerModule(null);
                        mapper.configure(null, true);
                        helper.configure(null, true);
                        other.enable(null);
                    }
                    void helper(ObjectMapper m) { m.setSerializationInclusion(null); }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-013", source);
        assertOnly(findings, "SB4-013", 4);
        assertEquals(List.of(7, 8, 10, 12), lines(findings));
    }

    @Test
    void builderConfiguration_isNotFlagged() {
        String source = """
                package demo;
                import tools.jackson.databind.json.JsonMapper;
                public class Sample {
                    JsonMapper mapper() {
                        return JsonMapper.builder().enable(null).build();
                    }
                }
                """;
        assertNone(RuleTestKit.java("SB4-013", source));
    }

    // ---------- SB4-014 checked exceptions ----------
    @Test
    void checkedJacksonExceptions_areFlagged() {
        String source = """
                package demo;
                import com.fasterxml.jackson.core.JsonProcessingException;
                import com.fasterxml.jackson.databind.JsonMappingException;
                public class Sample {
                    String write() throws JsonProcessingException { return ""; }
                    void read() {
                        try { } catch (JsonMappingException e) { }
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-014", source);
        assertOnly(findings, "SB4-014", 2);
        assertEquals(List.of(5, 7), lines(findings));
    }

    @Test
    void uncheckedJacksonException_isNotFlagged() {
        String source = """
                package demo;
                import tools.jackson.core.JacksonException;
                public class Sample {
                    String write() { return ""; }
                    void read() { try { } catch (JacksonException e) { } }
                }
                """;
        assertNone(RuleTestKit.java("SB4-014", source));
    }

    // ---------- SB4-035 enum feature constants ----------
    @Test
    void enumFeatureConstantsOnOldEnums_areP0() {
        String source = """
                package demo;
                import com.fasterxml.jackson.databind.SerializationFeature;
                import com.fasterxml.jackson.databind.DeserializationFeature;
                public class Sample {
                    void configure(Object mapper) {
                        mapper.enable(SerializationFeature.WRITE_ENUMS_USING_TO_STRING);
                        mapper.enable(SerializationFeature.INDENT_OUTPUT);
                        mapper.disable(DeserializationFeature.READ_UNKNOWN_ENUM_VALUES_AS_NULL);
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-035", source);
        assertOnly(findings, "SB4-035", 2);
        assertEquals(List.of(6, 8), lines(findings));
        assertEquals(Severity.P0, findings.get(0).severity());
    }

    @Test
    void enumFeatureOnJackson3EnumFeature_isNotFlagged() {
        String source = """
                package demo;
                import tools.jackson.databind.cfg.EnumFeature;
                public class Sample {
                    void configure(Object mapper) { mapper.enable(EnumFeature.WRITE_ENUMS_USING_TO_STRING); }
                }
                """;
        assertNone(RuleTestKit.java("SB4-035", source));
    }
}
