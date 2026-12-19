package io.quietstack.sb4.recipes;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Read-only view of the OpenRewrite YAML recipes shipped in {@code recipes/}. The parser is deliberately
 * tiny (name / displayName / description / recipeList) because the module has no runtime dependencies;
 * the build validates the full YAML structure with a real parser in the test suite.
 */
public final class RecipeCatalog {
    /** One recipe file as shipped. */
    public record Recipe(String fileName, String name, String displayName, String description, List<String> recipeList, String header) {
        public Recipe {
            recipeList = List.copyOf(recipeList);
        }
    }

    private static final Pattern NAME = Pattern.compile("^name:\\s*(\\S+)\\s*$");
    private static final Pattern DISPLAY = Pattern.compile("^displayName:\\s*(.+?)\\s*$");
    private static final Pattern DESCRIPTION = Pattern.compile("^description:\\s*(.+?)\\s*$");
    private static final Pattern ITEM = Pattern.compile("^\\s+-\\s+([^\\s#][^\\s:]*)(?::\\s*)?$");
    private static final Pattern LIST_START = Pattern.compile("^recipeList:\\s*$");
    private static final String INDEX = "recipes/index.txt";
    private static final List<String> DEFAULT_ORDER = List.of(
            "sb4-preflight-boot35.yml", "sb4-starters.yml", "sb4-jackson-3.yml", "sb4-mockito-bean.yml",
            "sb4-properties.yml", "sb4-security-7.yml", "sb4-hibernate-7.yml", "sb4-toolchain-jdk25.yml", "sb4-all.yml");

    private static final Map<String, Recipe> RECIPES = load();

    private RecipeCatalog() {
    }

    public static List<Recipe> all() {
        return Collections.unmodifiableList(new ArrayList<>(RECIPES.values()));
    }

    public static Recipe byName(String recipeName) {
        for (Recipe recipe : RECIPES.values()) {
            if (recipe.name().equals(recipeName)) {
                return recipe;
            }
        }
        return null;
    }

    public static Recipe byFileName(String fileName) {
        return RECIPES.get(fileName);
    }

    /** Raw YAML text of one recipe (for {@code sb4scan recipes export}). */
    public static String raw(String fileName) throws IOException {
        try (InputStream in = open(fileName)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, Recipe> load() {
        Map<String, Recipe> loaded = new TreeMap<>();
        List<String> fileNames = new ArrayList<>(DEFAULT_ORDER);
        try (InputStream index = RecipeCatalog.class.getClassLoader().getResourceAsStream(INDEX)) {
            if (index != null) {
                List<String> fromIndex = new BufferedReader(new InputStreamReader(index, StandardCharsets.UTF_8)).lines()
                        .map(String::trim).filter(s -> !s.isEmpty() && !s.startsWith("#")).collect(Collectors.toList());
                if (!fromIndex.isEmpty()) {
                    fileNames = fromIndex;
                }
            }
        } catch (IOException ignored) {
            // fall back to the default order
        }
        for (String fileName : fileNames) {
            try (InputStream in = open(fileName)) {
                if (in == null) {
                    continue;
                }
                String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                loaded.put(fileName, parse(fileName, text));
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read recipe " + fileName, e);
            }
        }
        return Collections.unmodifiableMap(loaded);
    }

    private static InputStream open(String fileName) {
        return RecipeCatalog.class.getClassLoader().getResourceAsStream("recipes/" + fileName);
    }

    static Recipe parse(String fileName, String text) {
        StringBuilder header = new StringBuilder();
        List<String> items = new ArrayList<>();
        String name = "";
        String displayName = "";
        String description = "";
        boolean inHeader = true;
        boolean inList = false;
        for (String line : text.split("\\R")) {
            String trimmed = line.trim();
            if (inHeader) {
                if (trimmed.equals("---")) {
                    inHeader = false;
                    continue;
                }
                header.append(trimmed.startsWith("#") ? trimmed.substring(1).trim() : trimmed).append('\n');
                continue;
            }
            if (LIST_START.matcher(line).find()) {
                inList = true;
                continue;
            }
            if (inList) {
                // recipeList entries may carry nested option lines (groupId:, newArtifactId:, ...); the list only
                // ends when the next top-level key starts at column 0
                if (!trimmed.isEmpty() && !Character.isWhitespace(line.charAt(0))) {
                    inList = false;
                } else {
                    Matcher item = ITEM.matcher(line);
                    if (item.find()) {
                        items.add(item.group(1));
                    }
                    continue;
                }
            }
            Matcher nameMatcher = NAME.matcher(line);
            if (nameMatcher.find()) {
                name = stripQuotes(nameMatcher.group(1));
            }
            Matcher displayMatcher = DISPLAY.matcher(line);
            if (displayMatcher.find()) {
                displayName = stripQuotes(displayMatcher.group(1));
            }
            Matcher descriptionMatcher = DESCRIPTION.matcher(line);
            if (descriptionMatcher.find()) {
                description = stripQuotes(descriptionMatcher.group(1));
            }
        }
        return new Recipe(fileName, name, displayName, description, items, header.toString().trim());
    }

    private static String stripQuotes(String value) {
        if (value.length() >= 2 && ((value.startsWith("'") && value.endsWith("'")) || (value.startsWith("\"") && value.endsWith("\"")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    /** Set of recipe names defined in this module (used to resolve composite references). */
    public static Set<String> names() {
        return RECIPES.values().stream().map(Recipe::name).collect(Collectors.toUnmodifiableSet());
    }
}
