package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.POM;
import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.legacyPom;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static io.quietstack.sb4.rules.RuleTestKit.pom;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** JDK-003, JDK-004, JDK-005 and JDK-016: APIs the JDK stopped shipping or sealed. */
class JdkRemovedApiRulesTest {

    // ---------- JDK-003 ----------
    @Test
    void removedJavaEeAndInternalImportsAndUsages_areP0() {
        List<Finding> findings = RuleTestKit.java("JDK-003", """
                package demo;
                import javax.xml.bind.JAXBContext;
                import javax.xml.bind.annotation.XmlElement;
                import javax.activation.DataHandler;
                import javax.xml.ws.WebEndpoint;
                import sun.misc.BASE64Encoder;
                import org.omg.CORBA.ORB;
                public class Sample {
                    javax.xml.bind.JAXBContext ctx;
                    Object codec() { return new com.sun.image.codec.jpeg.JPEGImageEncoderImpl(null); }
                    javax.sql.DataSource dataSource;
                    sun.misc.Unsafe unsafe;
                }
                """);
        assertOnly(findings, "JDK-003", 8);
        assertEquals(List.of(2, 3, 4, 5, 6, 7, 9, 10), lines(findings));
        assertEquals(Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(4).message().contains("java.util.Base64"), findings.get(4).message());
        assertTrue(findings.get(5).message().contains("CORBA"), findings.get(5).message());
    }

    @Test
    void jakartaAndSupportedReplacements_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-003", """
                package demo;
                import jakarta.xml.bind.JAXBContext;
                import jakarta.xml.bind.annotation.XmlElement;
                import jakarta.activation.DataHandler;
                import jakarta.xml.ws.WebEndpoint;
                import java.util.Base64;
                import javax.imageio.ImageIO;
                import javax.sql.DataSource;
                import org.springframework.stereotype.Service;
                public class Sample {
                    Object encode(byte[] b) { return Base64.getEncoder().encodeToString(b); }
                }
                """));
    }

    @Test
    void javaEeApiArtifactsInPom_areP0Below23AndP1Otherwise() {
        List<Finding> findings = pom("JDK-003", legacyPom("2.7.18", "1.8",
                "javax.xml.bind:jaxb-api:2.2.11", "javax.xml.bind:jaxb-api:2.3.1", "javax.xml.ws:jaxws-api:2.3.1",
                "javax.activation:javax.activation-api:1.2.0", "jakarta.xml.bind:jakarta.xml.bind-api:4.0.0"));
        assertOnly(findings, "JDK-003", 4);
        assertEquals(Severity.P0, findings.get(0).severity(), "jaxb-api 2.2.x predates the JDK 11-compatible line");
        assertEquals(Severity.P1, findings.get(1).severity());
        assertTrue(findings.get(0).message().contains("2.2.11 predates"), findings.get(0).message());
    }

    @Test
    void jakartaArtifactsInPom_areNotFlagged() {
        assertNone(pom("JDK-003", legacyPom("3.2.12", "17", "jakarta.xml.bind:jakarta.xml.bind-api:4.0.0",
                "jakarta.activation:jakarta.activation-api:2.1.0", "org.springframework.boot:spring-boot-starter-web")));
    }

    @Test
    void placeholderVersionsResolveBeforeComparisonAndUnresolvedOnesStayP1() {
        // 回归 B1：${jaxb.version} 曾被按 ASCII 比较误判为低于 2.3 → P0（Action 默认 fail-on: P0 直接误红）。
        String oldPlaceholder = """
                <project>
                  <properties><jaxb.version>2.2.11</jaxb.version></properties>
                  <dependencies>
                    <dependency><groupId>javax.xml.bind</groupId><artifactId>jaxb-api</artifactId><version>${jaxb.version}</version></dependency>
                  </dependencies>
                </project>
                """;
        List<Finding> old = pom("JDK-003", oldPlaceholder);
        assertOnly(old, "JDK-003", 1);
        assertEquals(Severity.P0, old.get(0).severity(), "the resolved 2.2.11 really predates 2.3");
        assertTrue(old.get(0).message().contains("2.2.11 predates"), old.get(0).message());

        String goodPlaceholder = """
                <project>
                  <properties><jaxb.version>2.3.3</jaxb.version></properties>
                  <dependencies>
                    <dependency><groupId>javax.xml.bind</groupId><artifactId>jaxb-api</artifactId><version>${jaxb.version}</version></dependency>
                  </dependencies>
                </project>
                """;
        List<Finding> good = pom("JDK-003", goodPlaceholder);
        assertOnly(good, "JDK-003", 1);
        assertEquals(Severity.P1, good.get(0).severity(), "resolved 2.3.3 meets the JDK 11-compatible line");
        assertTrue(good.get(0).message().contains("${jaxb.version}"), good.get(0).message());
        assertTrue(!good.get(0).message().contains("predates"), good.get(0).message());

        String unresolved = """
                <project>
                  <dependencies>
                    <dependency><groupId>javax.xml.bind</groupId><artifactId>jaxb-api</artifactId><version>${inherited.jaxb.version}</version></dependency>
                  </dependencies>
                </project>
                """;
        List<Finding> unknown = pom("JDK-003", unresolved);
        assertOnly(unknown, "JDK-003", 1);
        assertEquals(Severity.P1, unknown.get(0).severity(), "an unresolved placeholder is version-unknown, never a P0");
        assertTrue(unknown.get(0).message().contains("version unknown"), unknown.get(0).message());
        assertTrue(unknown.get(0).message().contains("${inherited.jaxb.version}"), unknown.get(0).message());
    }

    @Test
    void pluginEmbeddedDependenciesAreNotProjectDependencies() {
        // 回归 S6：jaxb2-maven-plugin 等插件自带 javax.xml.bind 依赖，不能当成项目依赖触发 JDK-003。
        String pluginDepPom = """
                <project>
                  <dependencies>
                    <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-web</artifactId></dependency>
                  </dependencies>
                  <build>
                    <plugins>
                      <plugin>
                        <groupId>org.codehaus.mojo</groupId>
                        <artifactId>jaxb2-maven-plugin</artifactId>
                        <version>3.1.0</version>
                        <dependencies>
                          <dependency><groupId>javax.xml.bind</groupId><artifactId>jaxb-api</artifactId><version>2.2.11</version></dependency>
                        </dependencies>
                      </plugin>
                    </plugins>
                  </build>
                </project>
                """;
        assertNone(pom("JDK-003", pluginDepPom));
    }

    // ---------- JDK-004 ----------
    @Test
    void securityManagerAccessControllerAndThreadStop_areP0() {
        List<Finding> findings = RuleTestKit.java("JDK-004", """
                package demo;
                import java.security.AccessController;
                import java.security.PrivilegedAction;
                public class Sample {
                    Object server;
                    Object executor;
                    void security() {
                        SecurityManager sm = System.getSecurityManager();
                        if (sm == null) { System.setSecurityManager(new SecurityManager()); }
                        String home = AccessController.doPrivileged((PrivilegedAction<String>) () -> System.getProperty("user.home"));
                    }
                    void threads() throws Exception {
                        Thread worker = new Thread(() -> {});
                        worker.setDaemon(true);
                        worker.start();
                        worker.stop();
                        worker.suspend();
                        new Thread().resume();
                        Thread.currentThread().stop();
                        server.stop();
                        executor.shutdown();
                    }
                }
                """);
        assertOnly(findings, "JDK-004", 9);
        assertEquals(List.of(2, 3, 8, 9, 10, 16, 17, 18, 19), lines(findings), "import lines and usage lines are both reported");
        assertEquals(Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(5).message().contains("UnsupportedOperationException"), findings.get(5).message());
        assertTrue(findings.get(6).message().contains("removed in JDK 20"), findings.get(6).message());
        assertTrue(findings.get(8).message().contains("UnsupportedOperationException"), findings.get(8).message());
    }

    @Test
    void modernThreadAndSecurityCode_isNotFlagged() {
        assertNone(RuleTestKit.java("JDK-004", """
                package demo;
                import java.security.AccessControlException;
                import java.util.concurrent.ExecutorService;
                import java.util.concurrent.locks.LockSupport;
                public class Sample {
                    void modern(ExecutorService executor, Thread worker, Object server) {
                        worker.interrupt();
                        worker.join();
                        server.stop();
                        executor.shutdown();
                        LockSupport.park();
                        try { Class.forName("demo.Sample"); } catch (AccessControlException | ClassNotFoundException e) { }
                    }
                }
                """));
    }

    // ---------- JDK-005 ----------
    @Test
    void unsafeMemoryAndFieldAccess_isP0() {
        List<Finding> findings = RuleTestKit.java("JDK-005", """
                package demo;
                import sun.misc.Unsafe;
                public class Sample {
                    private static final Unsafe UNSAFE = getUnsafe();
                    private static Unsafe getUnsafe() throws Exception {
                        java.lang.reflect.Field f = Unsafe.class.getDeclaredField("theUnsafe");
                        long offset = UNSAFE.objectFieldOffset(String.class.getDeclaredField("value"));
                        long memory = UNSAFE.allocateMemory(64);
                        return Unsafe.class.cast(f.get(null));
                    }
                }
                """);
        assertOnly(findings, "JDK-005", 6);
        assertEquals(List.of(2, 4, 5, 6, 7, 8), lines(findings));
        assertEquals(Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("JEP 471"), findings.get(0).message());
    }

    @Test
    void varHandleAndUnrelatedUnsafeWords_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-005", """
                package demo;
                import java.lang.invoke.MethodHandles;
                import java.lang.invoke.VarHandle;
                import java.nio.ByteBuffer;
                public class UnsafeHttpClient {
                    private static final VarHandle VALUE = MethodHandles.privateLookupIn(Sample.class, MethodHandles.lookup()).findVarHandle(Sample.class, "value", long.class);
                    ByteBuffer buffer = ByteBuffer.allocateDirect(64);
                }
                """));
    }

    // ---------- JDK-016 ----------
    @Test
    void soapDirectBufferReflectionAndInternalJaxb_areP1() {
        List<Finding> findings = RuleTestKit.java("JDK-016", """
                package demo;
                import javax.xml.soap.SOAPMessage;
                import sun.nio.ch.DirectBuffer;
                import java.nio.ByteBuffer;
                public class Sample {
                    void soap(SOAPMessage message) {}
                    Class<?> caller = sun.reflect.Reflection.getCallerClass();
                    Object cleaner(Object buffer) { return ((sun.nio.ch.DirectBuffer) buffer).attachment(); }
                    Object context() { return com.sun.xml.internal.bind.v2.ContextFactory.createContext(null); }
                    ByteBuffer plain() { return ByteBuffer.allocateDirect(8); }
                }
                """);
        assertOnly(findings, "JDK-016", 5);
        assertEquals(List.of(2, 3, 7, 8, 9), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(2).message().contains("JEP 259"), findings.get(2).message());
        assertTrue(findings.get(3).message().contains("--add-exports java.base/sun.nio.ch"), findings.get(3).message());
    }

    @Test
    void jakartaSoapAndStackWalker_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-016", """
                package demo;
                import jakarta.xml.soap.SOAPMessage;
                import java.lang.StackWalker;
                import java.lang.ref.Cleaner;
                import jakarta.xml.bind.JAXBContext;
                import sun.reflect.ReflectionFactory;
                public class Sample {
                    Class<?> caller() { return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass(); }
                    Object clean() { return Cleaner.create(); }
                }
                """));
    }
}
