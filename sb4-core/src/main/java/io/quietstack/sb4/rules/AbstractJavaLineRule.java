package io.quietstack.sb4.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;

/**
 * Regex over the comment- and literal-free view of a Java file. Subclasses supply the pattern and turn a
 * match into a message; they may also narrow the file set, skip single lines or narrow the severity from
 * project facts.
 */
public abstract class AbstractJavaLineRule extends AbstractRule {
    private final Pattern pattern;

    protected AbstractJavaLineRule(io.quietstack.sb4.model.RuleInfo info, Pattern pattern) {
        super(info, io.quietstack.sb4.source.FileKind.JAVA);
        this.pattern = pattern;
    }

    /** Human message for one match, or {@code null} to drop the match (e.g. a prefix the rule does not map). */
    protected abstract String message(Rule.ScanContext ctx, Matcher matcher, String codeLine, int lineNumber);

    protected Severity severity(Rule.ScanContext ctx) {
        return defaultSeverity();
    }

    /** Return false to skip the file entirely (for example: not a security configuration). */
    protected boolean appliesTo(Rule.ScanContext ctx) {
        return true;
    }

    /** Return false to skip one line (for example: import lines handled by another rule). */
    protected boolean lineApplies(String codeLine) {
        return true;
    }

    /** True to report at most one finding per line (rules whose alternatives can all match the same idiom). */
    protected boolean onePerLine() {
        return false;
    }

    @Override
    public List<Finding> scan(Rule.ScanContext ctx) {
        if (!appliesTo(ctx)) {
            return List.of();
        }
        List<Finding> findings = new ArrayList<>();
        List<String> lines = ctx.file().codeLines();
        for (int i = 0; i < lines.size(); i++) {
            String code = lines.get(i);
            if (!lineApplies(code)) {
                continue;
            }
            Matcher matcher = pattern.matcher(code);
            while (matcher.find()) {
                String message = message(ctx, matcher, code, i + 1);
                if (message != null) {
                    findings.add(finding(ctx, i + 1, message, severity(ctx)));
                    if (onePerLine()) {
                        break;
                    }
                }
            }
        }
        return findings;
    }
}
