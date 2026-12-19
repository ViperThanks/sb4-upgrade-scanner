package io.quietstack.sb4;

import java.nio.file.Files;
import java.nio.file.Path;

/** Locates the repository root from the working directory of any module's test run. */
public final class RepoRoot {
    private RepoRoot() {
    }

    public static Path locate() {
        Path current = Path.of("").toAbsolutePath();
        while (current != null) {
            if (Files.exists(current.resolve("samples/boot32-vulnerable/pom.xml"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("Could not locate repo root from " + Path.of("").toAbsolutePath());
    }
}
