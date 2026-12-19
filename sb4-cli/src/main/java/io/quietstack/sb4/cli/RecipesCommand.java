package io.quietstack.sb4.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;

import io.quietstack.sb4.recipes.RecipeCatalog;
import picocli.CommandLine;

@CommandLine.Command(
        name = "recipes",
        mixinStandardHelpOptions = true,
        description = "List or export the OpenRewrite YAML recipes that automate the mechanical findings.",
        subcommands = {CommandLine.HelpCommand.class, RecipesCommand.Export.class})
public class RecipesCommand implements Callable<Integer>, Out {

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
        java.io.PrintWriter stdout = out();
        stdout.printf("%-28s %-48s %s%n", "FILE", "RECIPE", "STEPS");
        for (RecipeCatalog.Recipe recipe : RecipeCatalog.all()) {
            stdout.printf("%-28s %-48s %d%n", recipe.fileName(), recipe.name(), recipe.recipeList().size());
        }
        stdout.println();
        stdout.println("Run one recipe (dry run):  mvn -B org.openrewrite.maven:rewrite-maven-plugin:REWRITE_MAVEN_VERSION:dryRun \\");
        stdout.println("  -Drewrite.recipeArtifactCoordinates=org.openrewrite.recipe:rewrite-spring:REWRITE_SPRING_VERSION \\");
        stdout.println("  -Drewrite.activeRecipes=io.quietstack.sb4recipes.sb4-starters");
        return 0;
    }

    @CommandLine.Command(
            name = "export",
            mixinStandardHelpOptions = true,
            description = "Copy every recipe YAML file into a directory (default: ./openrewrite/recipes).")
    static class Export implements Callable<Integer> {
        @CommandLine.Option(names = {"-d", "--dir"}, defaultValue = "openrewrite/recipes", description = "Target directory (default: ${DEFAULT-VALUE}).")
        Path dir;

        @CommandLine.Spec
        CommandLine.Model.CommandSpec spec;

        @CommandLine.ParentCommand
        RecipesCommand parent;

        @Override
        public Integer call() {
            try {
                Files.createDirectories(dir);
                for (RecipeCatalog.Recipe recipe : RecipeCatalog.all()) {
                    Files.writeString(dir.resolve(recipe.fileName()), RecipeCatalog.raw(recipe.fileName()));
                }
                parent.out().println("exported " + RecipeCatalog.all().size() + " recipes to " + dir.toAbsolutePath());
                return 0;
            } catch (IOException e) {
                parent.err().println("error: " + e.getMessage());
                return 1;
            }
        }
    }
}
