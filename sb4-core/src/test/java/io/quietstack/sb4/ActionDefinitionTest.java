package io.quietstack.sb4;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regression S5: action.yml run scripts must not interpolate inputs / step outputs directly (shell/command injection). */
class ActionDefinitionTest {

    @Test
    void actionInputsArePassedThroughEnvironmentVariablesNotInlinedIntoScripts() throws IOException {
        Path root = RepoRoot.locate();
        String content = Files.readString(root.resolve("action.yml"), StandardCharsets.UTF_8);
        assertFalse(content.contains("version=\"${{ inputs.version }}\""), "inputs.version must be passed via env");
        assertFalse(content.contains("${{ inputs.fail-on }} or above"), "inputs.fail-on must be passed via env");
        assertTrue(content.contains("SB4_VERSION: ${{ inputs.version }}"));
        assertTrue(content.contains("SCAN_VERSION: ${{ inputs.version }}"));
        assertTrue(content.contains("SB4_FAIL_ON: ${{ inputs.fail-on }}"));
        assertTrue(content.contains("SB4_SCAN_STATUS: ${{ steps.scan.outputs.scan-status }}"));
        assertTrue(content.contains("SB4_FINDINGS_COUNT: ${{ steps.scan.outputs.findings-count }}"));
        assertTrue(content.contains("default: '" + Version.VERSION + "'"), "the action default version must match the release version");
        assertTrue(content.contains("if [ ! -f \"$out/findings.json\" ]; then"), "missing findings.json should fail the step");
        assertTrue(content.contains("          exit 1\n        fi"), "the no-findings.json branch exits 1 instead of passing through status 0");
    }
}
