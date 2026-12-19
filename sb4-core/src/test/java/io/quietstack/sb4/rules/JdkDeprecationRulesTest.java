package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** JDK-010, JDK-011 and JDK-020: deprecated-for-removal APIs that still compile on JDK 25. */
class JdkDeprecationRulesTest {

    // ---------- JDK-010 ----------
    @Test
    void finalizeOverrides_areP1() {
        List<Finding> findings = RuleTestKit.java("JDK-010", """
                package demo;
                public class Sample {
                    @Override
                    protected void finalize() { }
                    public void finalize() throws Throwable { }
                    void finalizeOrder() { }
                    void finalize(String why) { }
                }
                """);
        assertOnly(findings, "JDK-010", 2);
        assertEquals(List.of(4, 5), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("JEP 421"), findings.get(0).message());
    }

    @Test
    void cleanerAndAutoCloseable_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-010", """
                package demo;
                import java.lang.ref.Cleaner;
                public class Sample implements AutoCloseable {
                    private static final Cleaner CLEANER = Cleaner.create();
                    @Override public void close() { }
                    void finalizeOrder() { }
                }
                """));
    }

    // ---------- JDK-011 ----------
    @Test
    void primitiveWrapperConstructors_areP1() {
        List<Finding> findings = RuleTestKit.java("JDK-011", """
                package demo;
                public class Sample {
                    Object all() {
                        Object o1 = new Integer(1);
                        Object o2 = new Long(2L);
                        Object o3 = new Double(3.0);
                        Object o4 = new Boolean(true);
                        Object o5 = new Character('c');
                        Object o6 = new Byte((byte) 1);
                        Object o7 = new Short((short) 1);
                        return new Float(1f);
                    }
                }
                """);
        assertOnly(findings, "JDK-011", 8);
        assertEquals(List.of(4, 5, 6, 7, 8, 9, 10, 11), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(3).message().contains("Boolean.valueOf"), findings.get(3).message());
    }

    @Test
    void valueOfFactoriesAndAtomicTypes_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-011", """
                package demo;
                import java.util.concurrent.atomic.AtomicInteger;
                public class Sample {
                    Object ok() {
                        Object a = Integer.valueOf(1);
                        Object b = Long.valueOf(2L).longValue();
                        Object c = Integer.parseInt("1");
                        Object d = new AtomicInteger(1);
                        return new IntegerList(1);
                    }
                    static final class IntegerList { IntegerList(int i) { } }
                }
                """));
    }

    // ---------- JDK-020 ----------
    @Test
    void systemExitRuntimeExecStringAndFinalizerCalls_areP1() {
        List<Finding> findings = RuleTestKit.java("JDK-020", """
                package demo;
                public class Sample {
                    void run(String cmd) throws Exception {
                        Runtime.getRuntime().exec(cmd);
                        Runtime.getRuntime().exec("ls -l");
                        Runtime.getRuntime().exec(new String[]{"/bin/sh", "-c", cmd});
                        Runtime.getRuntime().exec(cmd, new String[]{"A=1"});
                        new ProcessBuilder("/bin/sh", "-c", cmd).start();
                        System.exit(1);
                        System.exit(SpringApplication.exit(null));
                        Runtime.getRuntime().runFinalizersOnExit(true);
                        System.runFinalization();
                    }
                }
                """);
        assertOnly(findings, "JDK-020", 6);
        assertEquals(List.of(4, 5, 7, 9, 11, 12), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(3).message().contains("graceful shutdown"), findings.get(3).message());
        assertTrue(findings.get(4).message().contains("removed in JDK 11"), findings.get(4).message());
        assertTrue(findings.get(5).message().contains("JEP 421"), findings.get(5).message());
    }

    @Test
    void processBuilderSpringExitAndRuntimeQueries_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-020", """
                package demo;
                public class Sample {
                    void run(String cmd) throws Exception {
                        Runtime.getRuntime().exec(new String[]{"/bin/sh", "-c", cmd});
                        new ProcessBuilder("/bin/sh", "-c", cmd).start();
                        System.exit(SpringApplication.exit(null));
                        int cores = Runtime.getRuntime().availableProcessors();
                        String home = System.getProperty("user.home");
                    }
                }
                """));
    }
}
