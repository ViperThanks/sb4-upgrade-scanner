package io.quietstack.sb4.rules.jdk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.rules.Facts;
import io.quietstack.sb4.rules.AbstractRule;
import io.quietstack.sb4.rules.Rule;
import io.quietstack.sb4.source.FileKind;

/**
 * JVM flags in launch files (Dockerfile, *.sh, jvm.options, Procfile and {@code JAVA_OPTS}/{@code JAVA_TOOL_OPTIONS}
 * in manifests). These are the traps that pass every compile and test and only show up when the container starts.
 */
public final class JvmFlagRules {
    private static final java.util.regex.Pattern HEAP = java.util.regex.Pattern.compile("-Xmx(\\d+[kKmMgG]?)(?=[\\s\"'`\\\\)]|$)");

    private JvmFlagRules() {
    }

    /** JDK-002. */
    public static final class RemovedJvmFlags extends JdkRuleSupport.AbstractJvmOptionsRule {
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-002", "jvm-flags-removed",
                "JVM flags removed before JDK 21 in Dockerfiles, launch scripts and manifests (CMS, PermGen, legacy GC logging)",
                Severity.P0, 0.2,
                "Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. "
                        + "Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', "
                        + "the others only warn and change behaviour silently.",
                null, JdkRuleSupport.JEP_363);

        public RemovedJvmFlags() {
            super(INFO);
        }

        @Override
        protected void onLine(Rule.ScanContext ctx, String line, int lineNumber, List<Finding> out) {
            for (JdkRuleSupport.JvmFlagHit hit : JdkRuleSupport.flags(line)) {
                Facts.JvmFlag fact = Facts.REMOVED_JVM_FLAGS.get(hit.name());
                if (fact == null) {
                    continue;
                }
                String message;
                Severity severity;
                if (fact.fatal()) {
                    severity = Severity.P0;
                    message = hit.raw() + " was removed in " + fact.removedIn() + ": JDK 21/25 refuses to start with 'Unrecognized VM option "
                            + hit.name() + "', so the container crash-loops; use " + fact.replacement();
                } else {
                    severity = Severity.P1;
                    message = hit.raw() + " was removed in " + fact.removedIn() + ": JDK 21/25 only keeps a deprecated alias that emits "
                            + fact.replacement() + " unified logging instead of the legacy format, so GC log parsers and alerts keyed on the old lines stop working; use "
                            + fact.replacement();
                }
                out.add(finding(ctx, lineNumber, message, severity));
            }
        }
    }

    /** JDK-013. */
    public static final class ContainerMemoryFlags extends JdkRuleSupport.AbstractJvmOptionsRule {
        static final String LEGACY_CGROUP_FLAG = "UseCGroupMemoryLimitForHeap";
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-013", "jvm-container-memory",
                "Container JVM memory misconfiguration: removed -XX:+UseCGroupMemoryLimitForHeap, or a hardcoded -Xmx with no -XX:MaxRAMPercentage",
                Severity.P1, 0.3,
                "Drop UseCGroupMemoryLimitForHeap (cgroup limits are honoured automatically since JDK 10). Replace a fixed -Xmx with "
                        + "-XX:MaxRAMPercentage=75.0 so the heap follows the container memory limit; keep -Xms unset unless the workload needs it.",
                null, JdkRuleSupport.JAVA_MAN_PAGE);

        public ContainerMemoryFlags() {
            super(INFO);
        }

        @Override
        protected void onLine(Rule.ScanContext ctx, String line, int lineNumber, List<Finding> out) {
            for (JdkRuleSupport.JvmFlagHit hit : JdkRuleSupport.flags(line)) {
                if (hit.name().equals(LEGACY_CGROUP_FLAG)) {
                    out.add(finding(ctx, lineNumber,
                            hit.raw() + " was obsoleted in JDK 13 (container awareness is automatic since JDK 10): JDK 21/25 refuses to start with "
                                    + "'Unrecognized VM option', so the pod crash-loops — delete it and size the heap with -XX:MaxRAMPercentage",
                            Severity.P0));
                }
            }
            java.util.regex.Matcher heap = HEAP.matcher(line);
            if (!heap.find() || !JdkRuleSupport.projectHasContainerImage(ctx.project())
                    || JdkRuleSupport.projectHasMaxRamPercentage(ctx.project())) {
                return;
            }
            out.add(finding(ctx, lineNumber,
                    "hardcoded " + heap.group() + " in a container launch file ignores the cgroup memory limit (OOM-kill when the limit is lower, "
                            + "unused memory when it is higher): no -XX:MaxRAMPercentage found in any Dockerfile, script or manifest — use -XX:MaxRAMPercentage=75.0",
                    Severity.P1));
        }
    }

    /** JDK-017. */
    public static final class ZgcGenerationalFlags extends AbstractRule {
        static final String USE_ZGC = "UseZGC";
        static final String GENERATIONAL = "ZGenerational";
        static final RuleInfo INFO = JdkRuleSupport.meta("JDK-017", "jvm-zgc-generational",
                "ZGC mode not pinned: -XX:+UseZGC without -XX:+ZGenerational (JDK 21 runs non-generational), or -XX:-ZGenerational (ignored since JDK 24)",
                Severity.P1, 0.1,
                "Pin the mode for the fleet: JDK 21 needs -XX:+UseZGC -XX:+ZGenerational (JEP 439), JDK 23+ defaults to generational (JEP 474) and "
                        + "JDK 24+ ignores the flag with a warning (JEP 490). Remove -XX:-ZGenerational and keep the flag set identical across environments.",
                null, JdkRuleSupport.JEP_490);

        public ZgcGenerationalFlags() {
            super(INFO, FileKind.DOCKERFILE, FileKind.SCRIPT, FileKind.YAML);
        }

        @Override
        public List<Finding> scan(Rule.ScanContext ctx) {
            List<Finding> out = new ArrayList<>();
            List<String> lines = JdkRuleSupport.effectiveLines(ctx.file());
            boolean mentionsGenerational = false;
            for (String line : lines) {
                if (JdkRuleSupport.hasFlag(line, GENERATIONAL)) {
                    mentionsGenerational = true;
                    break;
                }
            }
            Set<Integer> reported = new HashSet<>();
            for (int i = 0; i < lines.size(); i++) {
                for (JdkRuleSupport.JvmFlagHit hit : JdkRuleSupport.flags(lines.get(i))) {
                    if (hit.name().equals(GENERATIONAL) && hit.isOff()) {
                        out.add(finding(ctx, i + 1,
                                hit.raw() + " selects non-generational ZGC, which was removed in JDK 24 (JEP 490): JDK 24/25 ignore the flag with a warning "
                                        + "and run generational ZGC, so the heap profile tuned on JDK 21 does not apply — delete the flag",
                                Severity.P1));
                        reported.add(i + 1);
                    } else if (hit.name().equals(USE_ZGC) && hit.isOn() && !mentionsGenerational && !reported.contains(i + 1)) {
                        out.add(finding(ctx, i + 1,
                                "-XX:+UseZGC without -XX:+ZGenerational: JDK 21 runs non-generational ZGC (JEP 439) while JDK 23+ runs generational "
                                        + "(JEP 474, the only mode since JDK 24), so the same script yields different heap behaviour per JDK — add -XX:+ZGenerational for JDK 21 "
                                        + "and drop it once the fleet is on 24+",
                                Severity.P1));
                        reported.add(i + 1);
                    }
                }
            }
            return out;
        }
    }

    static List<Rule> all() {
        List<Rule> rules = new ArrayList<>();
        rules.add(new RemovedJvmFlags());
        rules.add(new ContainerMemoryFlags());
        rules.add(new ZgcGenerationalFlags());
        return rules;
    }
}
