package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.POM;
import static io.quietstack.sb4.rules.RuleTestKit.VT_OFF;
import static io.quietstack.sb4.rules.RuleTestKit.VT_ON;
import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.file;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static io.quietstack.sb4.rules.RuleTestKit.pomWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VirtualThreadRulesTest {

    private static final String JDBC_POM = pomWith("spring-boot-starter-data-jpa");

    private static final String VT_ON_WITH_POOL = """
            spring:
              threads:
                virtual:
                  enabled: true
              datasource:
                hikari:
                  maximum-pool-size: %s
            """;

    // ---------- SB4-028 ----------
    @Test
    void virtualThreadsWithoutPoolSize_isP1() {
        List<Finding> findings = RuleTestKit.scan("SB4-028", file(RuleTestKit.YAML, VT_ON), file(POM, JDBC_POM));
        assertOnly(findings, "SB4-028", 1);
        assertEquals(Severity.P1, findings.get(0).severity());
        assertEquals(4, findings.get(0).line());
        assertTrue(findings.get(0).message().contains("defaults to 10 connections"));
    }

    @Test
    void virtualThreadsWithLowPoolSize_isP1AndSizedPool_isNotFlagged() {
        List<Finding> low = RuleTestKit.scan("SB4-028", file(RuleTestKit.YAML, VT_ON_WITH_POOL.formatted(5)), file(POM, JDBC_POM));
        assertOnly(low, "SB4-028", 1);
        assertEquals(7, low.get(0).line());
        assertTrue(low.get(0).message().contains("maximum-pool-size=5"));

        assertNone(RuleTestKit.scan("SB4-028", file(RuleTestKit.YAML, VT_ON_WITH_POOL.formatted(40)), file(POM, JDBC_POM)));
    }

    @Test
    void virtualThreadsDisabledOrNoJdbc_isNotFlagged() {
        assertNone(RuleTestKit.scan("SB4-028", file(RuleTestKit.YAML, VT_OFF), file(POM, JDBC_POM)));
        assertNone(RuleTestKit.scan("SB4-028", file(RuleTestKit.YAML, VT_ON), file(POM, pomWith("spring-boot-starter-web"))));
    }

    // ---------- SB4-029 ----------
    @Test
    void synchronizedBlockWithBlockingCalls_severityDependsOnVirtualThreads() {
        String source = """
                package demo;
                import javax.sql.DataSource;
                import java.sql.Connection;
                public class Sample {
                    private final DataSource dataSource;
                    Sample(DataSource dataSource) { this.dataSource = dataSource; }
                    String load(long id) {
                        synchronized (this) {
                            try (Connection c = dataSource.getConnection()) {
                                return String.valueOf(c);
                            } catch (Exception e) { throw new IllegalStateException(e); }
                        }
                    }
                    int pure() { synchronized (this) { return 1 + 1; } }
                }
                """;
        List<Finding> withVt = RuleTestKit.scan("SB4-029", file(RuleTestKit.MAIN_JAVA, source), file(RuleTestKit.YAML, VT_ON));
        assertOnly(withVt, "SB4-029", 1);
        assertEquals(Severity.P1, withVt.get(0).severity());
        assertEquals(8, withVt.get(0).line());
        assertTrue(withVt.get(0).message().contains("getConnection()@9"));

        List<Finding> withoutVt = RuleTestKit.scan("SB4-029", file(RuleTestKit.MAIN_JAVA, source), file(RuleTestKit.YAML, VT_OFF));
        assertOnly(withoutVt, "SB4-029", 1);
        assertEquals(Severity.P2, withoutVt.get(0).severity());
    }

    @Test
    void synchronizedMethodAndAllowPoolSuspension_areFlagged() {
        String source = """
                package demo;
                public class Sample {
                    public synchronized String fetch() throws InterruptedException {
                        Thread.sleep(10);
                        return "";
                    }
                    public String fine() { return ""; }
                }
                """;
        List<Finding> findings = RuleTestKit.scan("SB4-029", file(RuleTestKit.MAIN_JAVA, source), file(RuleTestKit.YAML, VT_ON));
        assertOnly(findings, "SB4-029", 1);
        assertEquals(3, findings.get(0).line());
        assertTrue(findings.get(0).message().startsWith("synchronized method"));

        String yaml = """
            spring:
              datasource:
                hikari:
                  allow-pool-suspension: true
            """;
        List<Finding> config = RuleTestKit.scan("SB4-029", file(RuleTestKit.YAML, yaml));
        assertOnly(config, "SB4-029", 1);
        assertEquals(4, config.get(0).line());
    }

    @Test
    void reentrantLockAndNonBlockingSynchronized_areNotFlagged() {
        String source = """
                package demo;
                import java.util.concurrent.locks.ReentrantLock;
                import java.sql.Connection;
                public class Sample {
                    private final ReentrantLock lock = new ReentrantLock();
                    String load(Connection c) throws Exception {
                        lock.lock();
                        try { return String.valueOf(c.prepareStatement("x")); } finally { lock.unlock(); }
                    }
                    synchronized int counter() { return 1; }
                }
                """;
        assertNone(RuleTestKit.scan("SB4-029", file(RuleTestKit.MAIN_JAVA, source), file(RuleTestKit.YAML, VT_ON)));
    }

    // ---------- SB4-030 ----------
    @Test
    void threadLocalSetWithoutRemove_staticFormatterAndMdc_areFlagged() {
        String source = """
                package demo;
                import org.slf4j.MDC;
                import java.text.SimpleDateFormat;
                public class Sample {
                    private static final ThreadLocal<String> USER = new ThreadLocal<>();
                    private static final ThreadLocal<String> CLEAN = new ThreadLocal<>();
                    private static final SimpleDateFormat FORMAT = new SimpleDateFormat("dd/MM");
                    void handle(String user) {
                        USER.set(user);
                        CLEAN.set(user);
                        MDC.put("user", user);
                        CLEAN.remove();
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.scan("SB4-030", file(RuleTestKit.MAIN_JAVA, source), file(RuleTestKit.YAML, VT_ON));
        assertOnly(findings, "SB4-030", 3);
        assertEquals(List.of(5, 7, 11), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("'USER'"));
    }

    @Test
    void cleanedThreadLocal_scopedValuesAndDateTimeFormatter_areNotFlagged() {
        String source = """
                package demo;
                import org.slf4j.MDC;
                import java.time.format.DateTimeFormatter;
                public class Sample {
                    private static final ThreadLocal<String> USER = new ThreadLocal<>();
                    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ISO_DATE;
                    void handle(String user) {
                        try {
                            USER.set(user);
                            MDC.put("user", user);
                        } finally {
                            USER.remove();
                            MDC.clear();
                        }
                    }
                }
                """;
        assertNone(RuleTestKit.scan("SB4-030", file(RuleTestKit.MAIN_JAVA, source), file(RuleTestKit.YAML, VT_ON)));
    }

    @Test
    void inheritableStrategyName_isFlagged() {
        String source = """
                package demo;
                import org.springframework.security.core.context.SecurityContextHolder;
                public class Sample {
                    void init() { SecurityContextHolder.setStrategyName("MODE_INHERITABLETHREADLOCAL"); }
                }
                """;
        List<Finding> findings = RuleTestKit.scan("SB4-030", file(RuleTestKit.MAIN_JAVA, source), file(RuleTestKit.YAML, VT_OFF));
        assertOnly(findings, "SB4-030", 1);
        assertEquals(Severity.P2, findings.get(0).severity());
    }

    // ---------- SB4-031 ----------
    @Test
    void platformPoolsAndIgnoredTaskProperties_areP2() {
        String source = """
                package demo;
                import java.util.concurrent.Executors;
                import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
                public class Sample {
                    private final java.util.concurrent.ExecutorService pool = Executors.newFixedThreadPool(8);
                    private final java.util.concurrent.ExecutorService vt = Executors.newVirtualThreadPerTaskExecutor();
                    ThreadPoolTaskExecutor executor() { return new ThreadPoolTaskExecutor(); }
                }
                """;
        List<Finding> findings = RuleTestKit.scan("SB4-031", file(RuleTestKit.MAIN_JAVA, source), file(RuleTestKit.YAML, VT_ON));
        assertOnly(findings, "SB4-031", 2);
        assertEquals(List.of(5, 7), lines(findings));
        assertEquals(Severity.P2, findings.get(0).severity());

        String yaml = """
            spring:
              threads:
                virtual:
                  enabled: true
              task:
                execution:
                  pool:
                    size: 16
                  simple:
                    concurrency-limit: 100
            """;
        List<Finding> config = RuleTestKit.scan("SB4-031", file(RuleTestKit.YAML, yaml));
        assertOnly(config, "SB4-031", 1);
        assertEquals(8, config.get(0).line());
    }

    @Test
    void taskPoolPropertiesWithoutVirtualThreads_areNotFlagged() {
        String yaml = """
            spring:
              threads:
                virtual:
                  enabled: false
              task:
                execution:
                  pool:
                    size: 16
            """;
        assertNone(RuleTestKit.scan("SB4-031", file(RuleTestKit.YAML, yaml)));
    }
}
