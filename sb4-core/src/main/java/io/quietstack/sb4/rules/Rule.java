package io.quietstack.sb4.rules;

import java.util.List;
import java.util.Set;

import io.quietstack.sb4.inventory.ProjectFacts;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.RuleInfo;
import io.quietstack.sb4.source.FileKind;
import io.quietstack.sb4.source.ProjectScan;
import io.quietstack.sb4.source.SourceFile;

/**
 * A deterministic detection rule. Rules are stateless: the same {@link ScanContext} always yields the same
 * findings, which makes every rule unit-testable with a positive and a negative fixture.
 */
public interface Rule {
    RuleInfo info();

    /** File kinds this rule wants to see; the scanner skips everything else before calling {@link #scan}. */
    Set<FileKind> targets();

    List<Finding> scan(ScanContext ctx);

    default String id() {
        return info().id();
    }

    /** Everything a rule may look at: the whole project, derived facts and the file currently under inspection. */
    record ScanContext(ProjectScan project, ProjectFacts facts, SourceFile file) {
        public boolean isTest() {
            return file.isTest();
        }

        public String rawLine(int lineNumber) {
            List<String> lines = file.lines();
            if (lineNumber < 1 || lineNumber > lines.size()) {
                return "";
            }
            return lines.get(lineNumber - 1);
        }

        /** True when the file is a Spring Security configuration (DSL rules only fire inside such files). */
        public boolean securityContext() {
            if (file.importsPrefix("org.springframework.security")) {
                return true;
            }
            for (String code : file.codeLines()) {
                if (code.contains("HttpSecurity") || code.contains("SecurityFilterChain") || code.contains("WebSecurityCustomizer")) {
                    return true;
                }
            }
            return false;
        }
    }
}
