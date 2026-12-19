package io.quietstack.sb4.rules;

import java.util.ArrayList;
import java.util.List;

import io.quietstack.sb4.inventory.ConfigEntry;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.source.FileKind;

/** Base for rules that inspect flattened YAML/properties entries of the file under inspection. */
public abstract class AbstractConfigRule extends AbstractRule {
    protected AbstractConfigRule(RuleInfo info) {
        super(info, FileKind.YAML, FileKind.PROPERTIES);
    }

    protected abstract void onEntry(ConfigEntry entry, Rule.ScanContext ctx, List<Finding> out);

    @Override
    public List<Finding> scan(Rule.ScanContext ctx) {
        List<Finding> out = new ArrayList<>();
        for (ConfigEntry entry : ctx.facts().configEntriesFor(ctx.file().relativePath())) {
            onEntry(entry, ctx, out);
        }
        return out;
    }
}
