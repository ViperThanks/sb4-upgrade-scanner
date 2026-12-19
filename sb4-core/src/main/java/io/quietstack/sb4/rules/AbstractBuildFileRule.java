package io.quietstack.sb4.rules;

import java.util.ArrayList;
import java.util.List;

import io.quietstack.sb4.inventory.BuildModel;
import io.quietstack.sb4.inventory.Dependency;
import io.quietstack.sb4.inventory.BuildPlugin;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.source.FileKind;

/**
 * Base for rules that inspect the dependencies and plugins of the build file under inspection. Both Maven
 * ({@code pom.xml}) and Gradle ({@code build.gradle}, {@code build.gradle.kts}, {@code libs.versions.toml})
 * files expose the same {@link BuildModel} view, so every dependency rule fires on either build tool with the
 * exact declaration line.
 */
public abstract class AbstractBuildFileRule extends AbstractRule {
    protected AbstractBuildFileRule(io.quietstack.sb4.model.RuleInfo info) {
        super(info, FileKind.POM, FileKind.GRADLE_BUILD);
    }

    protected void onDependency(Dependency dependency, Rule.ScanContext ctx, List<Finding> out) {
    }

    protected void onPlugin(BuildPlugin plugin, Rule.ScanContext ctx, List<Finding> out) {
    }

    @Override
    public List<Finding> scan(Rule.ScanContext ctx) {
        List<Finding> out = new ArrayList<>();
        BuildModel model = ctx.facts().buildFile(ctx.file().relativePath());
        if (model == null) {
            return out;
        }
        for (Dependency dependency : model.dependencies()) {
            onDependency(dependency, ctx, out);
        }
        for (BuildPlugin plugin : model.plugins()) {
            onPlugin(plugin, ctx, out);
        }
        return out;
    }
}
