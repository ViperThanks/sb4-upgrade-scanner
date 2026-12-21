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

/**
 * Loads a repository into a {@link ProjectScan}, skipping build output and VCS directories. Symbolic links are never
 * followed, files that are unreadable (permissions, vanished mid-walk) or not text are skipped and listed in
 * {@link ProjectScan#unreadable()} instead of aborting the scan.
 */
public final class ProjectLoader {
    /** Directories that never contain first-party source worth scanning. */
    public static final Set<String> SKIPPED_DIRS = Set.of(
            "target", "build", "out", ".git", ".gradle", ".idea", ".vscode", "node_modules", ".mvn",
            "expected-output", "expected-jdk8-output", "expected-gradle-output", ".sb4probe", "dist", "generated-sources");

    private static final long MAX_FILE_BYTES = 4L * 1024 * 1024;

    private ProjectLoader() {
    }

    /** Loads a scan root: validates the directory, resolves its real path (so a symlink root works), then walks files and skips unreadable entries. */
    public static ProjectScan load(Path root) throws IOException {
        Path absolute = root.toAbsolutePath().normalize();
        if (!Files.isDirectory(absolute)) {
            throw new IOException("Not a directory: " + root);
        }
        // 扫描根本身可能是符号链接（latest -> releases/v2.1）：walkFileTree 不跟随根链接会导致静默 0 findings，
        // 因此先用 toRealPath() 解析到真实目录；链接环会抛出 IOException 走既有错误路径。
        Path directory = absolute.toRealPath();
        List<SourceFile> files = new ArrayList<>();
        List<String> unreadable = new ArrayList<>();
        Files.walkFileTree(directory, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (!dir.equals(directory) && SKIPPED_DIRS.contains(dir.getFileName().toString())) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (attrs.isSymbolicLink() || attrs.size() > MAX_FILE_BYTES) {
                    return FileVisitResult.CONTINUE;
                }
                String relative = relativePath(directory, file);
                if (SourceFile.kindOf(relative) == FileKind.OTHER) {
                    return FileVisitResult.CONTINUE;
                }
                try {
                    if (looksLikeText(file)) {
                        files.add(SourceFile.load(directory, file));
                    }
                } catch (IOException | RuntimeException e) {
                    // a file that vanished or cannot be read mid-walk is reported, never fatal
                    unreadable.add(relative + " (" + e.getClass().getSimpleName() + ")");
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                // permission denied on a directory or file: skip that entry, keep scanning the rest of the tree
                unreadable.add(relativePath(directory, file) + " (" + exc.getClass().getSimpleName() + ")");
                return FileVisitResult.CONTINUE;
            }
        });
        files.sort(Comparator.comparing(SourceFile::relativePath));
        return new ProjectScan(directory, files, List.copyOf(unreadable));
    }

    private static String relativePath(Path root, Path file) {
        return root.relativize(file).toString().replace(file.getFileSystem().getSeparator(), "/");
    }

    private static boolean looksLikeText(Path file) throws IOException {
        byte[] head;
        try (InputStream in = Files.newInputStream(file)) {
            head = in.readNBytes(4096);
        }
        return TextFiles.looksLikeText(head);
    }
}
