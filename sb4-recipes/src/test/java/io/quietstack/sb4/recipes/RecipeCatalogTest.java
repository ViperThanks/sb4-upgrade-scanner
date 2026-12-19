package io.quietstack.sb4.recipes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validates the shipped OpenRewrite YAML with a real YAML parser (test-scoped jackson-dataformat-yaml)
 * and cross-checks the dependency-free {@link RecipeCatalog} against it.
 */
class RecipeCatalogTest {
    private static final Path RECIPES_DIR = Path.of("recipes").toAbsolutePath().normalize();
    private static final YAMLMapper YAML = new YAMLMapper();

    private static List<Path> yamlFiles() throws IOException {
        try (java.util.stream.Stream<Path> stream = Files.list(RECIPES_DIR)) {
            return stream.filter(p -> p.getFileName().toString().endsWith(".yml")).sorted().toList();
        }
    }

    @Test
    void atLeastSixRecipesAreShipped() throws IOException {
        assertTrue(yamlFiles().size() >= 6, "found " + yamlFiles().size());
        assertTrue(RecipeCatalog.all().size() >= 6);
        assertEquals(yamlFiles().size(), RecipeCatalog.all().size(), "catalog must list every recipes/*.yml file");
    }

    @Test
    void everyRecipeParsesWithRealYamlAndHasRequiredFields() throws IOException {
        Set<String> names = new HashSet<>();
        for (Path file : yamlFiles()) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            JsonNode node = YAML.readTree(text);
            assertEquals("specs.openrewrite.org/v1beta/recipe", node.path("type").asText(), file.toString());
            String name = node.path("name").asText();
            assertTrue(name.startsWith("io.quietstack.sb4recipes."), file + " name " + name);
            assertTrue(names.add(name), "duplicate recipe name " + name);
            assertFalse(node.path("displayName").asText().isBlank(), file + " displayName");
            assertFalse(node.path("description").asText().isBlank(), file + " description");
            JsonNode list = node.path("recipeList");
            assertTrue(list.isArray() && list.size() > 0, file + " recipeList");
            for (JsonNode item : list) {
                assertTrue(item.isTextual() || (item.isObject() && item.size() == 1), file + " recipe item " + item);
                String reference = item.isTextual() ? item.asText() : item.fieldNames().next();
                assertTrue(reference.matches("[a-z][\\w.-]*(\\.[\\w-]+){2,}"), file + " recipe reference " + reference);
            }
        }
    }

    @Test
    void headersCarryLicenseAndVersionAssumptions() throws IOException {
        for (Path file : yamlFiles()) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            assertTrue(text.startsWith("# SPDX-License-Identifier: Apache-2.0"), file + " license header");
            assertTrue(text.contains("verify against the target OpenRewrite BOM"), file + " version assumptions");
            assertTrue(text.contains("Version assumptions"), file + " version block");
            assertTrue(text.contains("rewrite-spring") || text.contains("rewrite-maven") || text.contains("rewrite-migrate-java"),
                    file + " names the BOM it was verified against");
        }
    }

    @Test
    void compositeChainReferencesOnlyKnownRecipes() {
        RecipeCatalog.Recipe all = RecipeCatalog.byFileName("sb4-all.yml");
        assertNotNull(all);
        Set<String> local = RecipeCatalog.names();
        for (String reference : all.recipeList()) {
            assertTrue(local.contains(reference) || reference.startsWith("org.openrewrite."), "unresolved reference " + reference);
        }
        assertTrue(all.recipeList().contains("io.quietstack.sb4recipes.sb4-preflight-boot35"));
        assertTrue(all.recipeList().indexOf("io.quietstack.sb4recipes.sb4-preflight-boot35") == 0, "pre-flight runs first");
        assertTrue(all.recipeList().indexOf("org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0")
                < all.recipeList().indexOf("io.quietstack.sb4recipes.sb4-jackson-3"), "Boot 4 upgrade precedes Jackson 3 pass");
    }

    @Test
    void dependencyFreeCatalogAgreesWithRealYamlParser() throws IOException {
        for (Path file : yamlFiles()) {
            JsonNode node = YAML.readTree(Files.readString(file, StandardCharsets.UTF_8));
            RecipeCatalog.Recipe recipe = RecipeCatalog.byFileName(file.getFileName().toString());
            assertNotNull(recipe, file.toString());
            assertEquals(node.path("name").asText(), recipe.name());
            assertEquals(node.path("displayName").asText().replace("'", "").replace("\"", ""), recipe.displayName());
            List<String> references = new ArrayList<>();
            for (JsonNode item : node.path("recipeList")) {
                references.add(item.isTextual() ? item.asText() : item.fieldNames().next());
            }
            assertEquals(references, recipe.recipeList(), file + " recipeList order");
            assertTrue(recipe.header().contains("Rules covered") || recipe.header().contains("Rule covered") || file.getFileName().toString().equals("sb4-all.yml"),
                    file + " header names the rules it automates");
        }
    }

    @Test
    void rawExportReproducesFileContent() throws IOException {
        for (Path file : yamlFiles()) {
            assertEquals(Files.readString(file, StandardCharsets.UTF_8), RecipeCatalog.raw(file.getFileName().toString()));
        }
        assertNull(RecipeCatalog.byFileName("missing.yml"));
    }

    private static void assertNull(Object value) {
        assertTrue(value == null, "expected null");
    }
}
