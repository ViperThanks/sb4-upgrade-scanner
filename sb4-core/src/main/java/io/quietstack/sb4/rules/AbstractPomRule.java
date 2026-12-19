package io.quietstack.sb4.rules;

import java.util.ArrayList;
import java.util.List;

import io.quietstack.sb4.inventory.PomModel;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.source.FileKind;

/** Base for rules that inspect the dependencies and build plugins of the POM under inspection. */
public abstract class AbstractPomRule extends AbstractRule {
    protected AbstractPomRule(io.quietstack.sb4.model.RuleInfo info) {
        super(info, FileKind.POM);
    }

    protected void onDependency(PomModel.Dependency dependency, Rule.ScanContext ctx, List<Finding> out) {
    }

    protected void onPlugin(PomModel.Plugin plugin, Rule.ScanContext ctx, List<Finding> out) {
    }

    @Override
    public List<Finding> scan(Rule.ScanContext ctx) {
        List<Finding> out = new ArrayList<>();
        PomModel pom = ctx.facts().pom(ctx.file().relativePath());
        if (pom == null) {
            return out;
        }
        for (PomModel.Dependency dependency : pom.dependencies()) {
            onDependency(dependency, ctx, out);
        }
        for (PomModel.Plugin plugin : pom.plugins()) {
            onPlugin(plugin, ctx, out);
        }
        return out;
    }
}
