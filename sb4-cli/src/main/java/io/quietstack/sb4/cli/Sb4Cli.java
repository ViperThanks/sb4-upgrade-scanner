package io.quietstack.sb4.cli;

import io.quietstack.sb4.Version;
import picocli.CommandLine;

/**
 * Entry point. {@code sb4scan scan <dir>} is the main command; {@code rules}, {@code facts} and {@code recipes}
 * expose the static metadata that a review needs to interpret the findings.
 */
@CommandLine.Command(
        name = "sb4scan",
        mixinStandardHelpOptions = true,
        versionProvider = Sb4Cli.ManifestVersion.class,
        description = "Static readiness scanner for the JDK 8/11/17 -> 21/25 + Spring Boot 3 -> 4 migration funnel: starter renames, Jackson 3, "
                + "Spring Security 7, @MockitoBean, Hibernate 7, moved properties, Java 25 virtual-thread risks, and the JDK runtime traps that only show up in "
                + "production (removed JVM flags, spring.factories, Unsafe, CLDR/UTF-8 defaults, legacy bytecode libraries). "
                + "Reads Maven and Gradle builds; --format sarif produces GitHub Code Scanning output. Deterministic, local, zero upload.",
        subcommands = {
                ScanCommand.class,
                RulesCommand.class,
                FactsCommand.class,
                RecipesCommand.class,
                CommandLine.HelpCommand.class})
public class Sb4Cli {

    public static void main(String[] args) {
        int exitCode = new CommandLine(new Sb4Cli()).execute(args);
        System.exit(exitCode);
    }

    /** picocli version provider: Implementation-Version from the shaded jar manifest, falling back to the constant. */
    public static final class ManifestVersion implements CommandLine.IVersionProvider {
        @Override
        public String[] getVersion() {
            String implemented = Sb4Cli.class.getPackage().getImplementationVersion();
            return new String[] {Version.TOOL_NAME + " " + (implemented == null ? Version.VERSION : implemented)};
        }
    }

}
