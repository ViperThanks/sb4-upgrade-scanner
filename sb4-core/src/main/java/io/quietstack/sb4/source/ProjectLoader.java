package io.quietstack.sb4.source;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Loads a repository into a {@link ProjectScan}, skipping build output and VCS directories. */
public final class ProjectLoader {
    /** Directories that never contain first-party source worth scanning. */
    public static final Set<String> SKIPPED_DIRS = Set.of(
            "target", "build", "out", ".git", ".gradle", ".idea", ".vscode", "node_modules", ".mvn",
            "expected-output", "expected-jdk8-output", "expected-gradle-output", ".sb4probe", "dist", "generated-sources");

    private static final long MAX_FILE_BYTES = 4L * 1024 * 1024;

    private ProjectLoader() {
    }

    public static ProjectScan load(Path root) throws IOException {
        Path absolute = root.toAbsolutePath().normalize();
        if (!Files.isDirectory(absolute)) {
            throw new IOException("Not a directory: " + root);
        }
        List<SourceFile> files = new ArrayList<>();
        Files.walkFileTree(absolute, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (!dir.equals(absolute) && SKIPPED_DIRS.contains(dir.getFileName().toString())) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (attrs.isSymbolicLink() || attrs.size() > MAX_FILE_BYTES) {
                    return FileVisitResult.CONTINUE;
                }
                String relative = absolute.relativize(file).toString().replace(file.getFileSystem().getSeparator(), "/");
                if (SourceFile.kindOf(relative) != FileKind.OTHER && looksLikeText(file)) {
                    files.add(SourceFile.load(absolute, file));
                }
                return FileVisitResult.CONTINUE;
            }
        });
        files.sort(Comparator.comparing(SourceFile::relativePath));
        return new ProjectScan(absolute, files);
    }

    private static boolean looksLikeText(Path file) throws IOException {
        byte[] head;
        try (InputStream in = Files.newInputStream(file)) {
            head = in.readNBytes(4096);
        }
        for (byte b : head) {
            if (b == 0) {
                return false;
            }
        }
        return true;
    }
}
