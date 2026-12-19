package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.DOCKERFILE;
import static io.quietstack.sb4.rules.RuleTestKit.K8S_YAML;
import static io.quietstack.sb4.rules.RuleTestKit.PROCFILE;
import static io.quietstack.sb4.rules.RuleTestKit.SCRIPT;
import static io.quietstack.sb4.rules.RuleTestKit.SPRING_FACTORIES;
import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.dockerfile;
import static io.quietstack.sb4.rules.RuleTestKit.file;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static io.quietstack.sb4.rules.RuleTestKit.scan;
import static io.quietstack.sb4.rules.RuleTestKit.script;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** JDK-001 (spring.factories) and the launch-file flag rules JDK-002, JDK-013 and JDK-017. */
class JdkAutoConfigurationAndJvmFlagRulesTest {

    private static final String LEGACY_SPRING_FACTORIES = """
            org.springframework.boot.autoconfigure.EnableAutoConfiguration=\\
            com.example.legacy.config.LegacyAutoConfiguration,\\
            com.example.legacy.config.RedisCacheAutoConfiguration
            org.springframework.context.ApplicationListener=com.example.legacy.listener.StartupListener
            """;

    // ---------- JDK-001 ----------
    @Test
    void enableAutoConfigurationKeyInSpringFactories_isP0() {
        List<Finding> findings = scan("JDK-001", file(SPRING_FACTORIES, LEGACY_SPRING_FACTORIES));
        assertOnly(findings, "JDK-001", 1);
        assertEquals(List.of(1), lines(findings));
        assertEquals(Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("2 class(es)"), findings.get(0).message());
    }

    @Test
    void springFactoriesWithOnlySupportedKeys_isNotFlagged() {
        String supported = """
                org.springframework.context.ApplicationListener=com.example.legacy.listener.StartupListener
                org.springframework.boot.env.EnvironmentPostProcessor=com.example.legacy.config.LegacyEnvironmentPostProcessor
                """;
        assertNone(scan("JDK-001", file(SPRING_FACTORIES, supported)));
        // the Boot 2.7+ imports file is a different, supported registration mechanism: not even loaded as a kind the rule targets
        assertEquals(io.quietstack.sb4.source.FileKind.OTHER,
                file("src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports",
                        "com.example.legacy.config.LegacyAutoConfiguration\n").kind());
    }

    // ---------- JDK-002 ----------
    @Test
    void removedGcAndPermGenFlagsInLaunchFiles_areP0OrP1() {
        List<Finding> findings = script("JDK-002", """
                #!/bin/bash
                set -e
                # Legacy JDK 8 GC tuning: CMS and PermGen are gone
                JAVA_OPTS="-XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:MaxPermSize=256m"
                JAVA_OPTS="$JAVA_OPTS -XX:+PrintGCDetails -XX:+PrintGCDateStamps"
                exec java $JAVA_OPTS -jar app.jar
                """);
        assertOnly(findings, "JDK-002", 5);
        assertEquals(List.of(4, 4, 4, 5, 5), lines(findings));
        List<Severity> severities = new ArrayList<>();
        for (Finding finding : findings) {
            severities.add(finding.severity());
            assertTrue(finding.message().contains("Unrecognized VM option") || finding.message().contains("deprecated alias"), finding.message());
        }
        assertEquals(List.of(Severity.P0, Severity.P0, Severity.P0, Severity.P1, Severity.P0), severities, "PrintGCDetails only warns, the rest abort startup");

        List<Finding> docker = dockerfile("JDK-002", "FROM openjdk:8\nENV JAVA_OPTS=\"-XX:+AggressiveOpts -XX:+TraceClassLoading -XX:+UseG1GC\"\n");
        assertOnly(docker, "JDK-002", 2);
        assertEquals(List.of(2, 2), lines(docker));

        List<Finding> manifest = scan("JDK-002", file(K8S_YAML, """
                apiVersion: apps/v1
                kind: Deployment
                spec:
                  containers:
                    - name: app
                      env:
                        - name: JAVA_TOOL_OPTIONS
                          value: "-XX:+UseParNewGC -XX:+PrintGCDetails"  # legacy flags
                """));
        assertOnly(manifest, "JDK-002", 2);
        assertEquals(List.of(8, 8), lines(manifest));
    }

    @Test
    void supportedJdk21FlagsAndCommentedOutFlags_areNotFlagged() {
        assertNone(script("JDK-002", """
                #!/bin/bash
                # JAVA_OPTS="-XX:+UseConcMarkSweepGC -XX:MaxPermSize=256m"
                JAVA_OPTS="-XX:+UseG1GC -Xlog:gc*:file=gc.log:time,uptime -XX:MaxRAMPercentage=75.0 -XX:+HeapDumpOnOutOfMemoryError"
                exec java $JAVA_OPTS -jar app.jar
                """));
        assertNone(dockerfile("JDK-002", "FROM eclipse-temurin:21-jre\nENV JAVA_OPTS=\"-XX:+UseZGC -XX:+ZGenerational -Xlog:gc\"\n"));
        assertNone(scan("JDK-002", file(PROCFILE, "web: java -XX:+UseParallelGC -Xmx1g -jar target/app.jar\n")));
    }

    // ---------- JDK-013 ----------
    @Test
    void legacyCgroupFlagAndHardcodedHeapWithoutMaxRamPercentage_areFlagged() {
        List<Finding> cgroup = script("JDK-013", """
                JAVA_OPTS="-XX:+UnlockExperimentalVMOptions -XX:+UseCGroupMemoryLimitForHeap -Xmx512m"
                exec java $JAVA_OPTS -jar app.jar
                """);
        assertOnly(cgroup, "JDK-013", 1);
        assertEquals(Severity.P0, cgroup.get(0).severity(), "the removed flag stops the JVM from starting");

        String containerized = """
                JAVA_OPTS="-XX:+UnlockExperimentalVMOptions -XX:+UseCGroupMemoryLimitForHeap"
                JAVA_OPTS="$JAVA_OPTS -Xms512m -Xmx512m"
                exec java $JAVA_OPTS -jar app.jar
                """;
        List<Finding> findings = scan("JDK-013", file(SCRIPT, containerized), file(DOCKERFILE, "FROM openjdk:8u212-jre-alpine\nCOPY app.jar app.jar\n"));
        assertOnly(findings, "JDK-013", 2);
        assertEquals(List.of(1, 2), lines(findings));
        assertEquals(Severity.P1, findings.get(1).severity(), "hardcoded heap is a behaviour change, not a startup failure");
        assertTrue(findings.get(1).message().contains("-Xmx512m"));

        List<Finding> dockerHeap = scan("JDK-013", file(DOCKERFILE, "FROM openjdk:8u212-jre-alpine\nENV JAVA_OPTS=\"-Xmx768m\"\n"));
        assertOnly(dockerHeap, "JDK-013", 1);
        assertEquals(List.of(2), lines(dockerHeap));
    }

    @Test
    void maxRamPercentageOrNoContainer_areNotFlagged() {
        assertNone(script("JDK-013", "JAVA_OPTS=\"-XX:MaxRAMPercentage=75.0 -XX:+UseContainerSupport -Xms256m\"\nexec java $JAVA_OPTS -jar app.jar\n"));
        assertNone(scan("JDK-013", file(SCRIPT, "JAVA_OPTS=\"-Xmx2g\"\n"), file(DOCKERFILE, "FROM eclipse-temurin:21-jre\nENV JAVA_OPTS=\"-XX:MaxRAMPercentage=70.0\"\n")),
                "MaxRAMPercentage in another launch file satisfies the check");
        assertNone(script("JDK-013", "JAVA_OPTS=\"-Xmx2g -XX:+UseG1GC\"\n"), "no Dockerfile: a developer script is not a container launch file");
    }

    // ---------- JDK-017 ----------
    @Test
    void zgcWithoutGenerationalPinAndNonGenerationalMode_areP1() {
        List<Finding> unpinned = dockerfile("JDK-017", "FROM eclipse-temurin:21-jre\nENV JAVA_OPTS=\"-XX:+UnlockExperimentalVMOptions -XX:+UseZGC -Xmx1g\"\n");
        assertOnly(unpinned, "JDK-017", 1);
        assertEquals(List.of(2), lines(unpinned));
        assertEquals(Severity.P1, unpinned.get(0).severity());
        assertTrue(unpinned.get(0).message().contains("JEP 439"));

        List<Finding> nonGenerational = dockerfile("JDK-017", "FROM eclipse-temurin:25-jre\nENV JAVA_OPTS=\"-XX:+UseZGC -XX:-ZGenerational\"\n");
        assertOnly(nonGenerational, "JDK-017", 1);
        assertTrue(nonGenerational.get(0).message().contains("JEP 490"));

        List<Finding> manifest = scan("JDK-017", file(K8S_YAML, """
                spec:
                  containers:
                    - name: app
                      env:
                        - name: JAVA_TOOL_OPTIONS
                          value: "-XX:+UseZGC -Xmx1g"
                """));
        assertOnly(manifest, "JDK-017", 1);
        assertEquals(List.of(6), lines(manifest));
    }

    @Test
    void pinnedGenerationalZgcAndOtherCollectors_areNotFlagged() {
        assertNone(dockerfile("JDK-017", "FROM eclipse-temurin:21-jre\nENV JAVA_OPTS=\"-XX:+UseZGC -XX:+ZGenerational\"\n"));
        assertNone(dockerfile("JDK-017", "FROM eclipse-temurin:25-jre\nENV JAVA_OPTS=\"-XX:+UseG1GC -XX:MaxRAMPercentage=75.0\"\n"));
        assertNone(script("JDK-017", "# ZGC: -XX:+UseZGC\nJAVA_OPTS=\"-XX:+UseParallelGC\"\n"));
    }
}
