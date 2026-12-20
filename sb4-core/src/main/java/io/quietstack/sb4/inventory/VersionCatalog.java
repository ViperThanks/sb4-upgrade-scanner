package io.quietstack.sb4.inventory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.source.BuildScriptText;

/**
 * Minimal reader for a Gradle version catalog ({@code gradle/libs.versions.toml}): the {@code [versions]},
 * {@code [libraries]} and {@code [plugins]} tables as flat key → value maps, enough to resolve
 * {@code libs.xxx.yyy} aliases to coordinates and plugin versions. No third-party TOML library.
 */
public final class VersionCatalog {
    public static final VersionCatalog EMPTY = new VersionCatalog("", Map.of());

    private static final Pattern TABLE = Pattern.compile("^\\s*\\[\\s*([\\w.-]+)\\s*]\\s*$");
    private static final Pattern KEY_VALUE = Pattern.compile("^\\s*(\"[^\"]+\"|'[^']+'|[\\w.-]+)\\s*=\\s*(.+?)\\s*$");
    private static final Pattern STRING = Pattern.compile("^(\"[^\"]*\"|'[^']*')$");
    private static final Pattern KEY = Pattern.compile("^(\"[^\"]+\"|'[^']+'|[\\w.-]+)\\s*=\\s*(.+)$");

    private final String path;
    private final Map<String, Map<String, String>> tables;

    private VersionCatalog(String path, Map<String, Map<String, String>> tables) {
        this.path = path;
        this.tables = tables;
    }

    public String path() {
        return path;
    }

    public static VersionCatalog parse(String path, List<String> rawLines) {
        List<String> lines = io.quietstack.sb4.source.BuildScriptText.toml(rawLines);
        Map<String, Map<String, String>> tables = new LinkedHashMap<>();
        String current = "";
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            Matcher table = TABLE.matcher(line);
            if (table.matches()) {
                current = table.group(1);
                continue;
            }
            String joined = line;
            while (startsInlineTable(joined) && !balanced(joined) && i + 1 < lines.size()) {
                joined = joined + " " + lines.get(++i);
            }
            Matcher entry = KEY_VALUE.matcher(joined);
            if (!entry.matches()) {
                continue;
            }
            tables.computeIfAbsent(current, k -> new LinkedHashMap<>()).put(unquote(entry.group(1)), entry.group(2).trim());
        }
        Map<String, Map<String, String>> frozen = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, String>> e : tables.entrySet()) {
            frozen.put(e.getKey(), Map.copyOf(e.getValue()));
        }
        return new VersionCatalog(path, frozen);
    }

    /** {@code [versions]} table: name → literal version. */
    public Map<String, String> versions() {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : tables.getOrDefault("versions", Map.of()).entrySet()) {
            out.put(e.getKey(), BuildScriptText.unquote(e.getValue()));
        }
        return Map.copyOf(out);
    }

    /** Resolves {@code libs.<dotted alias>} to library coordinates (Gradle treats dots, dashes and underscores in aliases alike). */
    public Library library(String dottedAlias) {
        String value = lookup("libraries", dottedAlias);
        return value == null ? null : libraryOf(value);
    }

    /** Resolves a {@code [libraries]} value: {@code "g:a:v"}, {@code { module = "g:a", version = "v" }} or group/name form. */
    public Library libraryOf(String value) {
        value = value.trim();
        if (STRING.matcher(value).matches()) {
            String[] parts = BuildScriptText.unquote(value).split(":");
            if (parts.length < 2) {
                return null;
            }
            return new Library(parts[0], parts[1], parts.length > 2 ? parts[2] : null);
        }
        Map<String, String> inline = inlineTable(value);
        if (inline.isEmpty()) {
            return null;
        }
        String module = BuildScriptText.unquote(inline.getOrDefault("module", ""));
        String group = BuildScriptText.unquote(inline.getOrDefault("group", ""));
        String name = BuildScriptText.unquote(inline.getOrDefault("name", ""));
        if (module.contains(":")) {
            int colon = module.indexOf(':');
            group = module.substring(0, colon);
            name = module.substring(colon + 1);
        }
        String version = inline.containsKey("version") ? BuildScriptText.unquote(inline.get("version")) : null;
        if (inline.containsKey("version.ref")) {
            version = versions().getOrDefault(BuildScriptText.unquote(inline.get("version.ref")), version);
        }
        if (group.isEmpty() || name.isEmpty()) {
            return null;
        }
        return new Library(group, name, version);
    }

    /** Resolves {@code libs.plugins.<dotted alias>} to a plugin declaration. */
    public PluginDeclaration plugin(String dottedAlias) {
        String value = lookup("plugins", dottedAlias);
        if (value == null) {
            return null;
        }
        value = value.trim();
        if (STRING.matcher(value).matches()) {
            String[] parts = BuildScriptText.unquote(value).split(":");
            return parts.length == 1 ? new PluginDeclaration(parts[0], null) : new PluginDeclaration(parts[0], parts[1]);
        }
        Map<String, String> inline = inlineTable(value);
        String id = BuildScriptText.unquote(inline.getOrDefault("id", ""));
        String version = inline.containsKey("version") ? BuildScriptText.unquote(inline.get("version")) : null;
        if (inline.containsKey("version.ref")) {
            version = versions().getOrDefault(BuildScriptText.unquote(inline.get("version.ref")), version);
        }
        return id.isEmpty() ? null : new PluginDeclaration(id, version);
    }

    /** True when {@code libs.plugins.<alias>} (or any table alias) exists: used to tell plugins from libraries. */
    public boolean hasPlugin(String dottedAlias) {
        return lookup("plugins", dottedAlias) != null;
    }

    private String lookup(String table, String dottedAlias) {
        Map<String, String> entries = tables.get(table);
        if (entries == null) {
            return null;
        }
        String alias = dottedAlias.replaceFirst("^libs\\.", "");
        if (entries.containsKey(alias)) {
            return entries.get(alias);
        }
        String wanted = normalize(alias);
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            if (normalize(entry.getKey()).equals(wanted)) {
                return entry.getValue();
            }
        }
        return null;
    }

    /**
     * Gradle generates the accessor from a catalog alias by treating {@code -}, {@code _} and {@code .} alike as
     * segment separators, so {@code spring_boot-starter.web}, {@code spring-boot-starter-web} and
     * {@code "spring.boot.starter.web"} are all {@code libs.spring.boot.starter.web}.
     */
    static String normalize(String alias) {
        return alias.replace('-', '.').replace('_', '.');
    }

    /** Splits an inline table body on top-level commas; values keep their quotes. */
    static Map<String, String> inlineTable(String value) {
        Map<String, String> out = new LinkedHashMap<>();
        if (!value.startsWith("{")) {
            return out;
        }
        String body = value.substring(1, value.endsWith("}") ? value.length() - 1 : value.length());
        for (String part : splitTopLevel(body)) {
            Matcher kv = KEY.matcher(part.trim());
            if (kv.matches()) {
                out.put(unquote(kv.group(1)), kv.group(2).trim());
            }
        }
        return out;
    }

    private static List<String> splitTopLevel(String body) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        String quote = null;
        int depth = 0;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (quote != null) {
                current.append(c);
                if (String.valueOf(c).equals(quote)) {
                    quote = null;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = String.valueOf(c);
            } else if (c == '{' || c == '[') {
                depth++;
            } else if (c == '}' || c == ']') {
                depth--;
            }
            if (c == ',' && depth == 0) {
                parts.add(current.toString());
                current.setLength(0);
                continue;
            }
            current.append(c);
        }
        if (!current.toString().isBlank()) {
            parts.add(current.toString());
        }
        return parts;
    }

    private static boolean startsInlineTable(String line) {
        int eq = line.indexOf('=');
        return eq >= 0 && line.substring(eq + 1).trim().startsWith("{");
    }

    private static boolean balanced(String line) {
        int depth = 0;
        for (char c : line.toCharArray()) {
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
            }
        }
        return depth <= 0;
    }

    private static String unquote(String key) {
        return BuildScriptText.unquote(key);
    }

    /** Group / artifact / version of a catalog library; version is null when the alias carries none. */
    public record Library(String groupId, String artifactId, String version) {
    }

    /** Plugin id and version from the catalog's {@code [plugins]} table. */
    public record PluginDeclaration(String id, String version) {
    }
}
