package io.quietstack.sb4.render;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.quietstack.sb4.Version;
import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.Facts;

/**
 * {@code report.html}: one self-contained file — inline CSS and JavaScript, no CDN, opens offline.
 * Findings are embedded as a JSON array and filtered client-side by severity and category.
 */
public final class HtmlRenderer {
    private HtmlRenderer() {
    }

    public static String render(ScanResult result) {
        EffortView estimate = new EffortView(result.estimate().personDaysLow(), result.estimate().personDaysMostLikely(),
                result.estimate().personDaysHigh());
        StringBuilder sb = new StringBuilder(64 * 1024);
        sb.append("<!doctype html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n");
        sb.append("<title>Spring Boot 4 Readiness — ").append(escape(result.target())).append("</title>\n");
        sb.append(STYLE);
        sb.append("</head>\n<body>\n<header>\n");
        sb.append("<h1>Spring Boot 4 Readiness</h1>\n");
        sb.append("<div class=\"meta\">Target <code>").append(escape(result.target())).append("</code> · Generated ")
                .append(escape(result.generatedAt().toString())).append(" · ").append(escape(Version.toolVersion()))
                .append(" · ").append(result.ruleCount()).append(" rules · profile ").append(escape(result.profile().id()))
                .append(" · facts verified on ").append(Facts.VERIFIED_ON).append("</div>\n");
        sb.append("<div class=\"kpi\">");
        kpi(sb, String.valueOf(result.counts().get(Severity.P0)), "P0 compile / start", "p0");
        kpi(sb, String.valueOf(result.counts().get(Severity.P1)), "P1 runtime behaviour", "p1");
        kpi(sb, String.valueOf(result.counts().get(Severity.P2)), "P2 maintenance", "p2");
        kpi(sb, estimate.mostLikely + " pd", "person-days (" + estimate.low + "–" + estimate.high + ")", "pd");
        sb.append("</div>\n</header>\n");

        sb.append("<main>\n<section>\n<h2>Category × severity</h2>\n<table class=\"heat\"><thead><tr><th>Category</th>");
        for (Severity severity : Severity.values()) {
            sb.append("<th>").append(severity).append("</th>");
        }
        sb.append("<th>Wave</th></tr></thead><tbody>\n");
        Map<Category, Map<Severity, Integer>> grid = new EnumMap<>(Category.class);
        for (Finding finding : result.findings()) {
            grid.computeIfAbsent(finding.rule().category(), c -> new EnumMap<>(Severity.class)).merge(finding.severity(), 1, Integer::sum);
        }
        for (Category category : Category.values()) {
            Map<Severity, Integer> row = grid.getOrDefault(category, Map.of());
            if (row.isEmpty()) {
                continue;
            }
            sb.append("<tr><td>").append(escape(category.title())).append("</td>");
            for (Severity severity : Severity.values()) {
                int count = row.getOrDefault(severity, 0);
                sb.append("<td class=\"").append(count == 0 ? "zero" : "sev-" + severity.name().toLowerCase(java.util.Locale.ROOT)).append("\">")
                        .append(count == 0 ? "·" : String.valueOf(count)).append("</td>");
            }
            sb.append("<td>W").append(category.wave()).append("</td></tr>\n");
        }
        sb.append("</tbody></table>\n</section>\n");

        sb.append("<section>\n<h2>Findings</h2>\n<nav id=\"filters\" aria-label=\"Filters\"></nav>\n");
        sb.append("<p class=\"hint\">").append(result.findings().size()).append(" findings · click a severity or category button to filter; click again to clear.</p>\n");
        sb.append("<table id=\"findings\"><thead><tr><th>ID</th><th>Sev</th><th>Rule</th><th>Category</th><th>Location</th><th>Message</th><th>Remediation</th><th>h</th></tr></thead><tbody id=\"rows\"></tbody></table>\n");
        sb.append("<noscript><p>JavaScript is disabled: the findings table needs it. The JSON and Markdown outputs contain the same data.</p></noscript>\n");
        sb.append("</section>\n</main>\n");

        sb.append("<script>\nconst FINDINGS = ").append(embeddedFindings(result)).append(";\n");
        sb.append("const RULES = ").append(embeddedRules(result)).append(";\n");
        sb.append(SCRIPT);
        sb.append("</script>\n</body>\n</html>\n");
        return sb.toString();
    }

    private static void kpi(StringBuilder sb, String value, String label, String cssClass) {
        sb.append("<div class=\"kpi-card ").append(cssClass).append("\"><b>").append(escape(value)).append("</b><span>")
                .append(escape(label)).append("</span></div>\n");
    }

    /** JSON array of findings, safe for inline embedding ({@code </} escaped). */
    static String embeddedFindings(ScanResult result) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Finding finding : result.findings()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", finding.id());
            item.put("severity", finding.severity().name());
            item.put("rule", finding.rule().id());
            item.put("category", finding.rule().category().id());
            item.put("file", finding.file());
            item.put("line", finding.line());
            item.put("snippet", finding.snippet());
            item.put("message", finding.message());
            item.put("remediation", finding.rule().remediation());
            item.put("hours", finding.estimatedHours());
            items.add(item);
        }
        return Json.write(items).trim().replace("</", "<\\/");
    }

    static String embeddedRules(ScanResult result) {
        Map<String, String> rules = new LinkedHashMap<>();
        for (Finding finding : result.findings()) {
            rules.putIfAbsent(finding.rule().id(), finding.rule().title());
        }
        return Json.write(rules).trim().replace("</", "<\\/");
    }

    static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private record EffortView(double low, double mostLikely, double high) {
    }

    private static final String STYLE = """
        <style>
        :root{--p0:#b91c1c;--p1:#b45309;--p2:#475569;--bg:#fafaf9;--fg:#1c1917;--line:#e7e5e4;--muted:#6b7280}
        *{box-sizing:border-box}
        body{margin:0;background:var(--bg);color:var(--fg);font:14px/1.45 ui-sans-serif,system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}
        header{padding:22px 28px;border-bottom:1px solid var(--line)}
        h1{margin:0 0 6px;font-size:22px}h2{font-size:16px;margin:22px 0 8px}
        .meta{color:var(--muted);font-size:13px}
        .kpi{display:flex;gap:12px;flex-wrap:wrap;margin-top:14px}
        .kpi-card{background:#fff;border:1px solid var(--line);border-radius:8px;padding:10px 14px;min-width:150px}
        .kpi-card b{display:block;font-size:24px}.kpi-card span{color:var(--muted);font-size:12px}
        .kpi-card.p0 b{color:var(--p0)}.kpi-card.p1 b{color:var(--p1)}.kpi-card.p2 b{color:var(--p2)}
        main{padding:0 28px 40px}
        table{border-collapse:collapse;width:100%;background:#fff}
        th,td{border:1px solid var(--line);padding:6px 8px;text-align:left;vertical-align:top;font-size:13px}
        th{background:#f5f5f4;position:sticky;top:0}
        #findings td:nth-child(6){min-width:280px}#findings td:nth-child(7){min-width:240px}
        td.s{font-weight:600}.s.P0{color:var(--p0)}.s.P1{color:var(--p1)}.s.P2{color:var(--p2)}
        .heat td.sev-p0{color:var(--p0);font-weight:600}.heat td.sev-p1{color:var(--p1);font-weight:600}.heat td.sev-p2{color:var(--p2);font-weight:600}.heat td.zero{color:#d6d3d1}
        code{font:12px/1.35 ui-monospace,SFMono-Regular,Menlo,monospace;background:#f5f5f4;padding:1px 4px;border-radius:3px;white-space:pre-wrap}
        nav{padding:6px 0;display:flex;gap:8px;flex-wrap:wrap}
        nav button{border:1px solid var(--line);background:#fff;border-radius:999px;padding:4px 10px;cursor:pointer;font-size:12px}
        nav button.on{background:var(--fg);color:#fff}
        .hint{color:var(--muted);font-size:12px;margin:4px 0 8px}
        footer{padding:12px 28px;color:var(--muted);font-size:12px;border-top:1px solid var(--line)}
        </style>
        """;

    private static final String SCRIPT = """
        const state = {sev: new Set(["P0","P1","P2"]), category: "all"};
        const CATEGORIES = [...new Set(FINDINGS.map(f => f.category))].sort();
        function esc(s){return String(s ?? "").replace(/[&<>"]/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;"}[c]))}
        function drawFilters(){
          const f=document.getElementById("filters");
          f.innerHTML=["P0","P1","P2"].map(s=>`<button data-sev="${s}" class="${state.sev.has(s)?"on":""}">${s}</button>`).join("")
            +["all",...CATEGORIES].map(c=>`<button data-cat="${c}" class="${state.category===c?"on":""}">${esc(c==="all"?"all categories":c)}</button>`).join("");
          f.querySelectorAll("button").forEach(b=>b.onclick=()=>{
            if(b.dataset.sev){state.sev.has(b.dataset.sev)?state.sev.delete(b.dataset.sev):state.sev.add(b.dataset.sev)}
            else{state.category=b.dataset.cat}
            drawFilters();drawRows();
          });
        }
        function drawRows(){
          const rows=FINDINGS.filter(f=>state.sev.has(f.severity)&&(state.category==="all"||f.category===state.category))
            .map(f=>`<tr><td>${esc(f.id)}</td><td class="s ${f.severity}">${f.severity}</td><td><code>${esc(f.rule)}</code> ${esc(RULES[f.rule]??"")}</td><td>${esc(f.category)}</td><td><code>${esc(f.file)}${f.line?":"+f.line:""}</code><div class="snip">${esc(f.snippet)}</div></td><td>${esc(f.message)}</td><td>${esc(f.remediation)}</td><td>${f.hours}</td></tr>`).join("");
          document.getElementById("rows").innerHTML=rows;
          document.querySelector(".hint").textContent=`${document.querySelectorAll("#rows tr").length} of ${FINDINGS.length} findings shown`;
        }
        drawFilters();drawRows();
        """;
}
