package io.quietstack.sb4.rules.jdk;

import java.util.ArrayList;
import java.util.List;

import io.quietstack.sb4.rules.Rule;

/** Every JDK 8 → 21/25 runtime rule (JDK-001..JDK-020). */
public final class JdkRules {
    private JdkRules() {
    }

    public static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.addAll(AutoConfigurationRules.all());
        rules.addAll(JvmFlagRules.all());
        rules.addAll(RemovedApiRules.all());
        rules.addAll(RuntimeShiftRules.all());
        rules.addAll(DeprecationRules.all());
        rules.addAll(ToolchainRules.all());
        return rules;
    }
}
