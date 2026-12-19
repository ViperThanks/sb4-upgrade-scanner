package io.quietstack.sb4.cli;

import java.nio.file.Files;
import java.nio.file.Path;

/** Finds the repository root from the module working directory of the test run. */
final class RepoPaths {
    private RepoPaths() {
    }

    static Path locate() {
        Path current = Path.of("").toAbsolutePath();
        while (current != null) {
            if (Files.exists(current.resolve("samples/boot32-vulnerable/pom.xml"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("repo root not found from " + Path.of("").toAbsolutePath());
    }
}
