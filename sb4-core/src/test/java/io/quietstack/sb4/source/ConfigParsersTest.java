package io.quietstack.sb4.source;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigParsersTest {

    @Test
    void yamlFlattenerBuildsDottedKeysWithLineNumbers() {
        List<YamlFlattener.Entry> entries = YamlFlattener.flatten(List.of(
                "spring:",
                "  application:",
                "    name: demo",
                "  threads:",
                "    virtual:",
                "      enabled: true   # inline comment",
                "  datasource:",
                "    url: jdbc:postgresql://db.example.com:5432/app?schema=public",
                "    username: app_user",
                "    hikari:",
                "      minimum-idle: 2",
                "      data-source-properties:",
                "        - key: cachePrepStmts",
                "          value: true",
                "server:",
                "  port: 8443",
                "---",
                "spring.config.activate.on-profile: prod",
                "other:",
                "  nested:",
                "    key: \"quoted value\""
        ));
        java.util.Map<String, YamlFlattener.Entry> byKey = entries.stream()
                .collect(Collectors.toMap(YamlFlattener.Entry::key, e -> e, (a, b) -> a));
        assertEquals("demo", byKey.get("spring.application.name").value());
        assertEquals(3, byKey.get("spring.application.name").line());
        assertEquals("true", byKey.get("spring.threads.virtual.enabled").value());
        assertEquals(6, byKey.get("spring.threads.virtual.enabled").line());
        assertEquals("jdbc:postgresql://db.example.com:5432/app?schema=public", byKey.get("spring.datasource.url").value());
        assertEquals("2", byKey.get("spring.datasource.hikari.minimum-idle").value());
        assertEquals("cachePrepStmts", byKey.get("spring.datasource.hikari.data-source-properties.key").value());
        assertEquals("prod", byKey.get("spring.config.activate.on-profile").value());
        assertEquals("quoted value", byKey.get("other.nested.key").value());
    }

    @Test
    void yamlFlattenerHandlesFlatDottedKeysAndIgnoresCommentedKeys() {
        List<YamlFlattener.Entry> entries = YamlFlattener.flatten(List.of(
                "# spring.threads.virtual.enabled: true",
                "spring.jpa.properties.hibernate.dialect: org.hibernate.dialect.PostgreSQLDialect",
                "management.endpoints.web.exposure.include: health,metrics",
                "  ",
                "list:",
                "  - a",
                "  - b"
        ));
        assertEquals(2, entries.size());
        assertEquals("spring.jpa.properties.hibernate.dialect", entries.get(0).key());
        assertEquals("health,metrics", entries.get(1).value());
    }

    @Test
    void yamlFlattenerSplitsKeyValuesLinearlyAndRejectsMalformedLines() {
        // 回归 S2：无冒号 + 大段空白的单行曾让懒惰量词 + \s* 二次回溯挂死（O(n·w)）；修复后必须线性完成。
        String hostile = "k" + " ".repeat(120_000) + "x";
        List<YamlFlattener.Entry> entries = assertTimeoutPreemptively(Duration.ofSeconds(3),
                () -> YamlFlattener.flatten(List.of("spring:", hostile, "  name: ok")));
        assertEquals(1, entries.size());
        assertEquals("spring.name", entries.get(0).key());
        assertEquals("ok", entries.get(0).value());

        List<YamlFlattener.Entry> edge = YamlFlattener.flatten(List.of(
                ": empty-key",
                "# comment: ignored",
                "no-colon " + " ".repeat(50_000),
                "url:http://no-space-after-colon",
                "key#hash: ignored",
                "trailing:   ",
                "  child: ok",
                "a   :   value   "));
        assertEquals(2, edge.size(), edge.toString());
        assertEquals("trailing.child", edge.get(0).key());
        assertEquals("ok", edge.get(0).value());
        assertEquals("a", edge.get(1).key());
        assertEquals("value", edge.get(1).value());
        assertTrue(YamlFlattener.stripComment("a: b # c").equals("a: b "));
    }

    @Test
    void propertiesParserHandlesCommentsSeparatorsAndContinuations() {
        List<PropertiesParser.Entry> entries = PropertiesParser.parse(List.of(
                "# a comment",
                "! another comment",
                "server.port=8443",
                "spring.mvc.locale : de_DE",
                "spring.resources.chain.cache=\\",
                "  true",
                "key.without.separator",
                "url=jdbc\\:postgresql://db/app"
        ));
        assertEquals(5, entries.size());
        assertEquals("server.port", entries.get(0).key());
        assertEquals("8443", entries.get(0).value());
        assertEquals(3, entries.get(0).line());
        assertEquals("spring.mvc.locale", entries.get(1).key());
        assertEquals("de_DE", entries.get(1).value());
        assertEquals("spring.resources.chain.cache", entries.get(2).key());
        assertEquals("true", entries.get(2).value());
        assertEquals(5, entries.get(2).line());
        assertEquals("key.without.separator", entries.get(3).key());
        assertEquals("", entries.get(3).value());
        assertEquals("jdbc\\:postgresql://db/app", entries.get(4).value());
    }
}
