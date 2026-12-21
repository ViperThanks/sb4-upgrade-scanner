package io.quietstack.sb4.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;

import io.quietstack.sb4.Scanner;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.ScanProfile;
import io.quietstack.sb4.model.ScanResult;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.render.HtmlRenderer;
import io.quietstack.sb4.render.JsonRenderer;
import io.quietstack.sb4.render.MarkdownRenderer;
import io.quietstack.sb4.render.ReportFormat;
import io.quietstack.sb4.render.SarifRenderer;
import picocli.CommandLine;
import picocli.CommandLine.Model.CommandSpec;

@CommandLine.Command(
        name = "scan",
        mixinStandardHelpOptions = true,
        description = "Scan a Maven or Gradle project directory and write findings.json, executive-summary.md, report.html and (with --format sarif) sb4-findings.sarif.")
public class ScanCommand implements Callable<Integer>, Out {

    @CommandLine.Parameters(index = "0", description = "Project directory (Maven or Gradle layout).")
    Path target;

    @CommandLine.Option(names = {"-o", "--out"}, defaultValue = "sb4-report", description = "Output directory (default: ${DEFAULT-VALUE}).")
    Path out;

    @CommandLine.Option(names = {"-f", "--format"}, defaultValue = "json,md,html",
            description = "Comma-separated outputs to write: json, md, html, sarif (default: ${DEFAULT-VALUE}).")
    String format;

    @CommandLine.Option(names = "--profile", defaultValue = "all", completionCandidates = ProfileCandidates.class,
            description = "Rule family to run: all (Spring Boot 3 -> 4 and JDK 8 -> 21/25), sb4 (SB4-* only) or jdk8-to-25 (JDK-* only). Default: ${DEFAULT-VALUE}.")
    String profile;

    @CommandLine.Option(names = "--fail-on", completionCandidates = SeverityCandidates.class,
            description = "Exit with code 2 when findings at this severity or above exist: P0, P1 or P2.")
    String failOn;

    @CommandLine.Option(names = "--quiet", description = "Print only the one-line summary.")
    boolean quiet;

    @CommandLine.Spec
    CommandSpec spec;

    private final java.io.PrintWriter outWriter;
    private final java.io.PrintWriter errWriter;

    public ScanCommand() {
        this.outWriter = null;
        this.errWriter = null;
    }

    /** Programmatic use (tests, IDE integrations): supply explicit writers. */
    public ScanCommand(java.io.PrintWriter outWriter, java.io.PrintWriter errWriter) {
        this.outWriter = outWriter;
        this.errWriter = errWriter;
    }

    @Override
    public java.io.PrintWriter out() {
        return outWriter != null ? outWriter : spec.commandLine().getOut();
    }

    @Override
    public java.io.PrintWriter err() {
        return errWriter != null ? errWriter : spec.commandLine().getErr();
    }

    @Override
    public Integer call() {
        java.io.PrintWriter stdout = out();
        java.io.PrintWriter stderr = err();
        if (!Files.isDirectory(target)) {
            stderr.println("error: not a directory: " + target);
            return 1;
        }
        java.util.List<ReportFormat> formats;
        try {
            formats = ReportFormat.parse(format);
        } catch (IllegalArgumentException e) {
            stderr.println("error: " + e.getMessage());
            return 1;
        }
        ScanProfile selectedProfile;
        try {
            selectedProfile = ScanProfile.fromId(profile);
        } catch (IllegalArgumentException e) {
            stderr.println("error: " + e.getMessage());
            return 1;
        }
        Severity threshold = null;
        if (failOn != null && !failOn.isBlank()) {
            try {
                threshold = Severity.fromString(failOn);
            } catch (IllegalArgumentException e) {
                stderr.println("error: " + e.getMessage());
                return 1;
            }
        }
        try {
            ScanResult result = new Scanner().scan(target, target.toString(), selectedProfile);
            for (String entry : result.unreadable()) {
                stderr.println("warning: could not read " + entry + "; skipped");
            }
            Files.createDirectories(out);
            if (formats.contains(ReportFormat.JSON)) {
                Files.writeString(out.resolve(ReportFormat.JSON.fileName()), JsonRenderer.render(result));
            }
            if (formats.contains(ReportFormat.MD)) {
                Files.writeString(out.resolve(ReportFormat.MD.fileName()), MarkdownRenderer.executiveSummary(result));
                Files.writeString(out.resolve("findings.md"), MarkdownRenderer.findingsCards(result));
            }
            if (formats.contains(ReportFormat.HTML)) {
                Files.writeString(out.resolve(ReportFormat.HTML.fileName()), HtmlRenderer.render(result));
            }
            if (formats.contains(ReportFormat.SARIF)) {
                Files.writeString(out.resolve(ReportFormat.SARIF.fileName()), SarifRenderer.render(result));
            }
            int p0 = result.counts().get(Severity.P0);
            int p1 = result.counts().get(Severity.P1);
            int p2 = result.counts().get(Severity.P2);
            stdout.printf("sb4scan %s: %d findings (P0=%d P1=%d P2=%d) in %s [profile=%s] · %.1f person-days (range %.1f–%.1f) · rules=%d%n",
                    result.toolVersion(), result.findings().size(), p0, p1, p2, result.target(), result.profile().id(),
                    result.estimate().personDaysMostLikely(), result.estimate().personDaysLow(),
                    result.estimate().personDaysHigh(), result.ruleCount());
            if (!quiet) {
                for (ReportFormat reportFormat : formats) {
                    stdout.println("  wrote " + out.resolve(reportFormat.fileName()));
                }
                if (formats.contains(ReportFormat.MD)) {
                    stdout.println("  wrote " + out.resolve("findings.md"));
                }
                printTopRules(stdout, result);
            }
            if (threshold != null && exceeds(result, threshold)) {
                stdout.println("fail-on threshold " + threshold + " met; exiting 2");
                return 2;
            }
            return 0;
        } catch (IOException e) {
            stderr.println("error: " + e.getMessage());
            return 1;
        } catch (RuntimeException e) {
            // 兜底：任何规则/解析器的运行时异常都转成单行可读错误（不打印整段栈），避免 Action 日志不可读
            stderr.println("error: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return 1;
        }
    }

    private static boolean exceeds(ScanResult result, Severity threshold) {
        for (Severity severity : Severity.values()) {
            if (severity.rank() <= threshold.rank() && result.counts().get(severity) > 0) {
                return true;
            }
        }
        return false;
    }

    private static void printTopRules(java.io.PrintWriter stdout, ScanResult result) {
        java.util.Map<String, Integer> perRule = new java.util.LinkedHashMap<>();
        for (Finding finding : result.findings()) {
            perRule.merge(finding.severity() + " " + finding.rule().id() + " " + finding.rule().name(), 1, Integer::sum);
        }
        stdout.println("  top rules:");
        perRule.entrySet().stream().limit(8).forEach(e -> stdout.println("    " + e.getKey() + " ×" + e.getValue()));
    }

    /** Completion candidates for --fail-on. */
    static final class SeverityCandidates implements Iterable<String> {
        @Override
        public java.util.Iterator<String> iterator() {
            return java.util.Arrays.asList("P0", "P1", "P2").iterator();
        }
    }

    /** Completion candidates for --profile. */
    static final class ProfileCandidates implements Iterable<String> {
        @Override
        public java.util.Iterator<String> iterator() {
            return ScanProfile.ids().iterator();
        }
    }
}
