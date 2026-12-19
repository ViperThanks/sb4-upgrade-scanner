package io.quietstack.sb4.render;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.quietstack.sb4.Version;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.Facts;

/** {@code findings.json}: deterministic, sorted, insertion-ordered. */
public final class JsonRenderer {
    private JsonRenderer() {
    }

    public static String render(ScanResult result) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schema", Version.SCHEMA);
        root.put("tool", Version.TOOL_NAME);
        root.put("toolVersion", result.toolVersion());
        root.put("generatedAt", result.generatedAt().toString());
        root.put("factsVerifiedOn", Facts.VERIFIED_ON);
        root.put("target", result.target());
        root.put("profile", result.profile().id());
        root.put("ruleCount", result.ruleCount());

        Map<String, Object> project = new LinkedHashMap<>();
        project.put("modules", result.facts().moduleCount());
        project.put("javaFiles", result.facts().javaFileCount());
        project.put("linesScanned", result.facts().totalLines());
        project.put("bootParentVersion", result.facts().bootParentVersion());
        project.put("javaRelease", result.facts().javaRelease());
        project.put("virtualThreadsEnabled", result.facts().virtualThreadsEnabled());
        project.put("hikariMaximumPoolSize", result.facts().hikariMaximumPoolSize());
        project.put("usesJdbc", result.facts().usesJdbc());
        project.put("usesJackson", result.facts().usesJackson());
        root.put("project", project);

        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("P0", result.counts().get(Severity.P0));
        counts.put("P1", result.counts().get(Severity.P1));
        counts.put("P2", result.counts().get(Severity.P2));
        counts.put("total", result.counts().total());
        root.put("counts", counts);

        Map<String, Object> estimate = new LinkedHashMap<>();
        estimate.put("personDaysLow", result.estimate().personDaysLow());
        estimate.put("personDaysMostLikely", result.estimate().personDaysMostLikely());
        estimate.put("personDaysHigh", result.estimate().personDaysHigh());
        estimate.put("findingsHours", result.estimate().findingsHours());
        estimate.put("moduleOverheadHours", result.estimate().moduleOverheadHours());
        estimate.put("regressionGuardHours", result.estimate().regressionGuardHours());
        estimate.put("ciWaveHours", result.estimate().ciWaveHours());
        estimate.put("regressionGuards", result.estimate().regressionGuards());
        estimate.put("contingencyMultiplier", result.estimate().contingencyMultiplier());
        root.put("estimate", estimate);

        List<Map<String, Object>> findings = new ArrayList<>();
        for (Finding finding : result.findings()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", finding.id());
            item.put("ruleId", finding.rule().id());
            item.put("ruleName", finding.rule().name());
            item.put("severity", finding.severity().name());
            item.put("category", finding.rule().category().id());
            item.put("file", finding.file());
            item.put("line", finding.line());
            item.put("snippet", finding.snippet());
            item.put("message", finding.message());
            item.put("remediation", finding.rule().remediation());
            item.put("estimatedHours", finding.estimatedHours());
            item.put("recipe", finding.rule().recipe());
            findings.add(item);
        }
        root.put("findings", findings);
        return Json.write(root);
    }
}
