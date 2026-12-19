package io.quietstack.sb4.cli;

import java.util.concurrent.Callable;

import io.quietstack.sb4.rules.Facts;
import picocli.CommandLine;

@CommandLine.Command(
        name = "facts",
        mixinStandardHelpOptions = true,
        description = "Print the version-sensitive facts table (moved properties, package moves, javax remnants) the rules rely on.",
        subcommands = CommandLine.HelpCommand.class)
public class FactsCommand implements Callable<Integer>, Out {

    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;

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
        out().println(Facts.markdown());
        return 0;
    }
}
