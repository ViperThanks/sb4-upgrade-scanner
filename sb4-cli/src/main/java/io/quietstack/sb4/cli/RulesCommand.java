package io.quietstack.sb4.cli;

import java.util.concurrent.Callable;

import io.quietstack.sb4.model.Category;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.ScanProfile;
import io.quietstack.sb4.render.ReportFormat;
import io.quietstack.sb4.rules.Facts;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.rules.RuleCatalog;
import picocli.CommandLine;

@CommandLine.Command(
        name = "rules",
        mixinStandardHelpOptions = true,
        description = "List the rule catalog with ids, categories, default severity and effort per finding.",
        subcommands = CommandLine.HelpCommand.class)
public class RulesCommand implements Callable<Integer>, Out {

    @CommandLine.Option(names = {"-f", "--format"}, defaultValue = "table", description = "table, md or json (default: ${DEFAULT-VALUE}).")
    String format;

    @CommandLine.Option(names = "--profile", defaultValue = "all", completionCandidates = ScanCommand.ProfileCandidates.class,
            description = "List one rule family only: all, sb4 or jdk8-to-25. Default: ${DEFAULT-VALUE}.")
    String profile;

    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;

    @CommandLine.ParentCommand
    Sb4Cli parent;

    @Override
    public java.io.PrintWriter out() {
        return spec.commandLine().getOut();
    }

    @Override
    public java.io.PrintWriter err() {
        return spec.commandLine().getErr();
    }

    @Override
    public Integer call() {
        java.io.PrintWriter stdout = out();
        java.util.List<Rule> rules;
        try {
            rules = RuleCatalog.all(ScanProfile.fromId(profile));
        } catch (IllegalArgumentException e) {
            err().println("error: " + e.getMessage());
            return 1;
        }
        switch (format.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "json" -> stdout.println(ReportFormat.rulesJson(rules));
            case "md" -> stdout.println(RuleCatalog.markdownTable(rules));
            case "table" -> printTable(stdout, rules, profile);
            default -> {
                err().println("error: unknown format '" + format + "' (expected table, md or json)");
                return 1;
            }
        }
        return 0;
    }

    private static void printTable(java.io.PrintWriter stdout, java.util.List<Rule> rules, String profile) {
        stdout.printf("%-8s %-34s %-17s %-4s %-5s %s%n", "ID", "RULE", "CATEGORY", "SEV", "H", "DETECTS");
        for (RuleInfo info : rules.stream().map(r -> r.info()).toList()) {
            stdout.printf("%-8s %-34s %-17s %-4s %-5s %s%n", info.id(), info.name(), info.category().id(),
                    info.defaultSeverity(), info.unitHours(), info.title());
        }
        stdout.println();
        stdout.println(rules.size() + " rules (profile " + profile + ") · categories: "
                + String.join(", ", RuleCatalog.byCategory(rules).keySet().stream().map(Category::id).toList()));
    }
}
