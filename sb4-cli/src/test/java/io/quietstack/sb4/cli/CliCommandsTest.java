package io.quietstack.sb4.cli;

import io.quietstack.sb4.render.ReportFormat;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CliCommandsTest {

    static final Path SAMPLE = RepoPaths.locate().resolve("samples/boot32-vulnerable");

    static CommandLine cli(StringWriter out, StringWriter err) {
        return new CommandLine(new Sb4Cli()).setOut(new PrintWriter(out, true)).setErr(new PrintWriter(err, true));
    }

    @Test
    void versionAndHelpWork() {
        StringWriter out = new StringWriter();
        int code = cli(out, new StringWriter()).execute("--version");
        assertEquals(0, code);
        assertTrue(out.toString().contains("sb4-upgrade-scanner 0.3.1"));

        StringWriter help = new StringWriter();
        assertEquals(0, cli(help, new StringWriter()).execute("--help"));
        String text = help.toString();
        for (String command : List.of("scan", "rules", "facts", "recipes")) {
            assertTrue(text.contains(command), command);
        }
        StringWriter scanHelp = new StringWriter();
        assertEquals(0, cli(scanHelp, new StringWriter()).execute("scan", "--help"));
        assertTrue(scanHelp.toString().contains("--profile"), scanHelp.toString());
        assertTrue(scanHelp.toString().contains("jdk8-to-25"), scanHelp.toString());
    }

    @Test
    void rulesCommandSupportsTableMarkdownAndJsonAndProfiles() {
        StringWriter table = new StringWriter();
        assertEquals(0, cli(table, new StringWriter()).execute("rules"));
        assertTrue(table.toString().contains("SB4-008"));
        assertTrue(table.toString().contains("JDK-010"));
        assertTrue(table.toString().contains("57 rules (profile all)"));
        assertTrue(table.toString().contains("jdk"), "categories line names the JDK category");

        StringWriter json = new StringWriter();
        assertEquals(0, cli(json, new StringWriter()).execute("rules", "--format", "json"));
        assertTrue(json.toString().contains("\"ruleCount\": 57"));

        StringWriter md = new StringWriter();
        assertEquals(0, cli(md, new StringWriter()).execute("rules", "--format", "md"));
        assertTrue(md.toString().startsWith("| ID | Rule |"));

        StringWriter jdkTable = new StringWriter();
        assertEquals(0, cli(jdkTable, new StringWriter()).execute("rules", "--profile", "jdk8-to-25"));
        assertTrue(jdkTable.toString().contains("20 rules (profile jdk8-to-25)"));
        assertFalse(jdkTable.toString().contains("SB4-"));

        StringWriter jdkJson = new StringWriter();
        assertEquals(0, cli(jdkJson, new StringWriter()).execute("rules", "--format", "json", "--profile", "sb4"));
        assertTrue(jdkJson.toString().contains("\"ruleCount\": 37"));

        StringWriter bad = new StringWriter();
        StringWriter err = new StringWriter();
        assertEquals(1, cli(bad, err).execute("rules", "--format", "yaml"));
        assertTrue(err.toString().contains("unknown format"));
        assertEquals(1, cli(bad, err).execute("rules", "--profile", "nope"));
        assertTrue(err.toString().contains("Unknown profile"));
    }

    @Test
    void factsCommandPrintsVerifiedOnDateAndJvmFlagTable() {
        StringWriter out = new StringWriter();
        assertEquals(0, cli(out, new StringWriter()).execute("facts"));
        assertTrue(out.toString().contains("Verified on: " + io.quietstack.sb4.rules.Facts.VERIFIED_ON));
        assertTrue(out.toString().contains("## JVM flags removed before JDK 21"));
        assertTrue(out.toString().contains("UseConcMarkSweepGC"));
    }

    @Test
    void recipesListAndExport() throws Exception {
        StringWriter out = new StringWriter();
        assertEquals(0, cli(out, new StringWriter()).execute("recipes"));
        assertTrue(out.toString().contains("io.quietstack.sb4recipes.sb4-all"));
        assertTrue(out.toString().contains("io.quietstack.sb4recipes.sb4-jackson-3"));

        Path dir = Files.createTempDirectory("sb4-recipes");
        StringWriter export = new StringWriter();
        assertEquals(0, cli(export, new StringWriter()).execute("recipes", "export", "--dir", dir.toString()));
        assertTrue(export.toString().startsWith("exported 9 recipes"));
        assertTrue(Files.exists(dir.resolve("sb4-all.yml")));
        assertTrue(Files.readString(dir.resolve("sb4-starters.yml")).startsWith("# SPDX-License-Identifier: Apache-2.0"));
    }

    @Test
    void unknownCommandFailsWithPicocliExitCode() {
        StringWriter err = new StringWriter();
        int code = cli(new StringWriter(), err).execute("frobnicate");
        assertEquals(CommandLine.ExitCode.USAGE, code);
    }

    @Test
    void reportFormatEmptySelectionMeansEveryOutput() {
        assertEquals(List.of(ReportFormat.JSON, ReportFormat.MD, ReportFormat.HTML, ReportFormat.SARIF), ReportFormat.parse(null));
        assertEquals(List.of(ReportFormat.SARIF), ReportFormat.parse("sarif"));
    }
}
