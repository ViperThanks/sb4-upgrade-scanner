package io.quietstack.sb4.rules;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.source.FileKind;

/** Shared plumbing: rule metadata, target kinds and snippet extraction. */
public abstract class AbstractRule implements Rule {
    public static final int SNIPPET_WIDTH = 140;

    private final RuleInfo info;
    private final Set<FileKind> targets;

    protected AbstractRule(RuleInfo info, FileKind first, FileKind... rest) {
        this.info = info;
        this.targets = EnumSet.of(first, rest);
    }

    @Override
    public RuleInfo info() {
        return info;
    }

    @Override
    public Set<FileKind> targets() {
        return targets;
    }

    protected Severity defaultSeverity() {
        return info.defaultSeverity();
    }

    protected Finding finding(Rule.ScanContext ctx, int line, String message, Severity severity) {
        return new Finding("", info, severity, ctx.file().relativePath(), line, snippet(ctx, line), message);
    }

    protected Finding projectFinding(Rule.ScanContext ctx, String file, String message, Severity severity) {
        return new Finding("", info, severity, file, 0, "", message);
    }

    private static String snippet(Rule.ScanContext ctx, int line) {
        String raw = ctx.rawLine(line).trim();
        return truncate(raw, SNIPPET_WIDTH);
    }

    public static String truncate(String value, int max) {
        if (value.length() <= max) {
            return value;
        }
        return value.substring(0, max - 1) + "…";
    }
}
