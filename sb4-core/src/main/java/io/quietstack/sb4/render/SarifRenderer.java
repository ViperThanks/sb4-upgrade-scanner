package io.quietstack.sb4.render;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.quietstack.sb4.Version;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.Severity;

/**
 * SARIF 2.1.0 output for GitHub Code Scanning ({@code --format sarif}, file {@code sb4-findings.sarif}).
 * Zero dependencies: built on the deterministic {@link Json} writer. Paths are repository-relative forward-slash
 * URIs (never absolute), P0 maps to {@code error}, P1 to {@code warning} and P2 to {@code note}.
 */
public final class SarifRenderer {
    public static final String SCHEMA_URI = "https://json.schemastore.org/sarif-2.1.0.json";
    public static final String SARIF_VERSION = "2.1.0";
    public static final String INFORMATION_URI = "https://github.com/ViperThanks/sb4-upgrade-scanner";
    /** GitHub resolves relative artifact URIs against this base id. */
    public static final String SRCROOT = "%SRCROOT%";
    public static final String FINGERPRINT_KEY = "sb4/finding/v1";

    private SarifRenderer() {
    }

    public static String render(ScanResult result) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("$schema", SCHEMA_URI);
        root.put("version", SARIF_VERSION);
        Map<String, Object> run = new LinkedHashMap<>();
        run.put("tool", tool(result));
        Map<String, Object> invocation = new LinkedHashMap<>();
        invocation.put("executionSuccessful", true);
        invocation.put("endTimeUtc", result.generatedAt().toString());
        Map<String, Object> invocationProperties = new LinkedHashMap<>();
        invocationProperties.put("profile", result.profile().id());
        invocationProperties.put("rulesEvaluated", result.ruleCount());
        invocation.put("properties", invocationProperties);
        run.put("invocations", List.of(invocation));
        run.put("columnKind", "utf16CodeUnits");
        run.put("originalUriBaseIds", Map.of(SRCROOT, Map.of("uri", "file:///")));
        run.put("results", results(result));
        root.put("runs", List.of(run));
        return Json.write(root);
    }

    /** {@code tool.driver}: identity plus every rule that produced at least one finding, in first-seen order. */
    static Map<String, Object> tool(ScanResult result) {
        Map<String, Object> driver = new LinkedHashMap<>();
        driver.put("name", Version.TOOL_NAME);
        driver.put("version", Version.VERSION);
        driver.put("semanticVersion", Version.VERSION);
        driver.put("informationUri", INFORMATION_URI);
        driver.put("rules", rules(result));
        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("driver", driver);
        return tool;
    }

    static List<Map<String, Object>> rules(ScanResult result) {
        List<Map<String, Object>> rules = new ArrayList<>();
        for (Finding finding : result.findings()) {
            if (indexOf(rules, finding.rule().id()) >= 0) {
                continue;
            }
            rules.add(rule(finding));
        }
        return rules;
    }

    static Map<String, Object> rule(Finding finding) {
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("id", finding.rule().id());
        rule.put("name", finding.rule().name());
        Map<String, Object> shortDescription = new LinkedHashMap<>();
        shortDescription.put("text", finding.rule().title());
        rule.put("shortDescription", shortDescription);
        Map<String, Object> fullDescription = new LinkedHashMap<>();
        fullDescription.put("text", finding.rule().title() + ". " + finding.rule().remediation());
        rule.put("fullDescription", fullDescription);
        Map<String, Object> help = new LinkedHashMap<>();
        help.put("text", finding.rule().remediation());
        rule.put("help", help);
        rule.put("helpUri", finding.rule().reference());
        Map<String, Object> defaultConfiguration = new LinkedHashMap<>();
        defaultConfiguration.put("level", level(finding.rule().defaultSeverity()));
        rule.put("defaultConfiguration", defaultConfiguration);
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("category", finding.rule().category().id());
        properties.put("unitHours", finding.rule().unitHours());
        if (finding.rule().recipe() != null) {
            properties.put("openRewriteRecipe", finding.rule().recipe());
        }
        rule.put("properties", properties);
        return rule;
    }

    static List<Map<String, Object>> results(ScanResult result) {
        List<Map<String, Object>> results = new ArrayList<>();
        Map<String, Integer> ruleIndex = new LinkedHashMap<>();
        for (Finding finding : result.findings()) {
            ruleIndex.putIfAbsent(finding.rule().id(), ruleIndex.size());
        }
        for (Finding finding : result.findings()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("ruleId", finding.rule().id());
            item.put("ruleIndex", ruleIndex.get(finding.rule().id()));
            item.put("level", level(finding.severity()));
            Map<String, Object> message = new LinkedHashMap<>();
            message.put("text", finding.message());
            item.put("message", message);
            item.put("locations", List.of(location(finding)));
            Map<String, Object> fingerprints = new LinkedHashMap<>();
            fingerprints.put(FINGERPRINT_KEY, finding.rule().id() + ":" + finding.file() + ":" + finding.line());
            item.put("partialFingerprints", fingerprints);
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("remediation", finding.rule().remediation());
            properties.put("unitHours", finding.estimatedHours());
            if (finding.snippet() != null && !finding.snippet().isEmpty()) {
                properties.put("snippet", finding.snippet());
            }
            item.put("properties", properties);
            results.add(item);
        }
        return results;
    }

    static Map<String, Object> location(Finding finding) {
        Map<String, Object> artifact = new LinkedHashMap<>();
        artifact.put("uri", uri(finding.file()));
        artifact.put("uriBaseId", SRCROOT);
        Map<String, Object> physical = new LinkedHashMap<>();
        physical.put("artifactLocation", artifact);
        Map<String, Object> region = new LinkedHashMap<>();
        region.put("startLine", finding.line() > 0 ? finding.line() : 1);
        physical.put("region", region);
        Map<String, Object> location = new LinkedHashMap<>();
        location.put("physicalLocation", physical);
        return location;
    }

    /** SARIF level for a severity: P0 → error, P1 → warning, P2 → note. */
    public static String level(Severity severity) {
        return switch (severity) {
            case P0 -> "error";
            case P1 -> "warning";
            case P2 -> "note";
        };
    }

    /**
     * Repository-relative path as a URI reference: forward slashes, percent-encoded outside the unreserved set,
     * never absolute.
     */
    public static String uri(String relativePath) {
        StringBuilder sb = new StringBuilder(relativePath.length());
        for (byte raw : relativePath.getBytes(StandardCharsets.UTF_8)) {
            char c = (char) (raw & 0xFF);
            if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '-' || c == '.' || c == '_' || c == '~' || c == '/') {
                sb.append(c);
            } else {
                sb.append('%').append(String.format("%02X", raw & 0xFF));
            }
        }
        return sb.toString();
    }

    private static int indexOf(List<Map<String, Object>> rules, String id) {
        for (int i = 0; i < rules.size(); i++) {
            if (id.equals(rules.get(i).get("id"))) {
                return i;
            }
        }
        return -1;
    }
}
