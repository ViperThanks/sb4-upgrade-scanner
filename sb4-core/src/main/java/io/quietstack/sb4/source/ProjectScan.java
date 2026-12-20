package io.quietstack.sb4.source;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * All files of one scan, indexed by kind. Paths are relative to the root and use forward slashes. Entries the
 * loader could not read (permissions, files that disappeared while walking) are listed in {@link #unreadable()}.
 */
public final class ProjectScan {
    private final Path root;
    private final List<SourceFile> files;
    private final List<String> unreadable;
    private final Map<FileKind, List<SourceFile>> byKind;

    public ProjectScan(Path root, List<SourceFile> files) {
        this(root, files, List.of());
    }

    public ProjectScan(Path root, List<SourceFile> files, List<String> unreadable) {
        this.root = root;
        this.files = List.copyOf(files);
        this.unreadable = List.copyOf(unreadable);
        Map<FileKind, List<SourceFile>> index = new EnumMap<>(FileKind.class);
        for (FileKind kind : FileKind.values()) {
            index.put(kind, new ArrayList<>());
        }
        for (SourceFile file : this.files) {
            index.get(file.kind()).add(file);
        }
        Map<FileKind, List<SourceFile>> frozen = new EnumMap<>(FileKind.class);
        for (Map.Entry<FileKind, List<SourceFile>> entry : index.entrySet()) {
            frozen.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        this.byKind = Map.copyOf(frozen);
    }

    public Path root() {
        return root;
    }

    public List<SourceFile> files() {
        return files;
    }

    /** Repository-relative paths (with the reason) that could not be read and were skipped. */
    public List<String> unreadable() {
        return unreadable;
    }

    public List<SourceFile> files(FileKind kind) {
        return byKind.getOrDefault(kind, List.of());
    }

    public SourceFile byPath(String relativePath) {
        for (SourceFile file : files) {
            if (file.relativePath().equals(relativePath)) {
                return file;
            }
        }
        return null;
    }
}
