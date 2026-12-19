package io.quietstack.sb4.render;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.rules.RuleCatalog;

/** Output formats the CLI can write. */
public enum ReportFormat {
    JSON("json", "findings.json"),
    MD("md", "executive-summary.md"),
    HTML("html", "report.html"),
    /** SARIF 2.1.0 for GitHub Code Scanning. */
    SARIF("sarif", "sb4-findings.sarif");

    private final String id;
    private final String fileName;

    ReportFormat(String id, String fileName) {
        this.id = id;
        this.fileName = fileName;
    }

    public String id() {
        return id;
    }

    public String fileName() {
        return fileName;
    }

    public static ReportFormat fromId(String id) {
        for (ReportFormat format : values()) {
            if (format.id.equals(id.trim().toLowerCase(java.util.Locale.ROOT))) {
                return format;
            }
        }
        throw new IllegalArgumentException("Unknown format '" + id + "' (expected one of json, md, html, sarif)");
    }

    /** Parses {@code json,md,html,sarif}; empty means all formats. */
    public static List<ReportFormat> parse(String commaSeparated) {
        if (commaSeparated == null || commaSeparated.isBlank()) {
            return List.of(values());
        }
        java.util.LinkedHashSet<ReportFormat> set = new java.util.LinkedHashSet<>();
        for (String part : commaSeparated.split(",")) {
            set.add(fromId(part));
        }
        return List.copyOf(set);
    }

    /** Static rule catalog as JSON (for {@code sb4scan rules --format json}). */
    public static String rulesJson() {
        return rulesJson(RuleCatalog.all());
    }

    public static String rulesJson(List<Rule> rules) {
        java.util.List<Map<String, Object>> rulesList = new java.util.ArrayList<>();
        for (Rule rule : rules) {
            RuleInfo info = rule.info();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", info.id());
            item.put("name", info.name());
            item.put("title", info.title());
            item.put("category", info.category().id());
            item.put("defaultSeverity", info.defaultSeverity().name());
            item.put("unitHours", info.unitHours());
            item.put("remediation", info.remediation());
            item.put("recipe", info.recipe());
            item.put("reference", info.reference());
            rulesList.add(item);
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schema", "sb4-rules/v1");
        root.put("ruleCount", rulesList.size());
        root.put("rules", rulesList);
        return Json.write(root);
    }
}
