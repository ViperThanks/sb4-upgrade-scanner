package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.DOCKERFILE;
import static io.quietstack.sb4.rules.RuleTestKit.POM;
import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.dockerfile;
import static io.quietstack.sb4.rules.RuleTestKit.file;
import static io.quietstack.sb4.rules.RuleTestKit.legacyPom;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static io.quietstack.sb4.rules.RuleTestKit.pom;
import static io.quietstack.sb4.rules.RuleTestKit.scan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** JDK-009, JDK-012 and JDK-019: dependencies and build toolchain pins. */
class JdkToolchainRulesTest {

    private static final String LEGACY_BUILD = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>demo</groupId>
              <artifactId>demo</artifactId>
              <version>1.0.0</version>
              <properties>
                <java.version>1.8</java.version>
                <maven.compiler.source>1.8</maven.compiler.source>
                <maven.compiler.target>1.8</maven.compiler.target>
              </properties>
              <build>
                <plugins>
                  <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-compiler-plugin</artifactId>
                    <version>3.8.1</version>
                    <configuration>
                      <source>1.8</source>
                      <target>1.8</target>
                    </configuration>
                  </plugin>
                  <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-surefire-plugin</artifactId>
                    <version>2.22.2</version>
                  </plugin>
                </plugins>
              </build>
            </project>
            """;

    private static final String MODERN_BUILD = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>demo</groupId>
              <artifactId>demo</artifactId>
              <version>1.0.0</version>
              <properties>
                <java.version>21</java.version>
                <maven.compiler.release>21</maven.compiler.release>
              </properties>
              <build>
                <plugins>
                  <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-compiler-plugin</artifactId>
                    <version>3.13.0</version>
                    <configuration>
                      <release>21</release>
                      <parameters>true</parameters>
                    </configuration>
                  </plugin>
                  <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-surefire-plugin</artifactId>
                    <version>3.5.3</version>
                  </plugin>
                </plugins>
              </build>
            </project>
            """;

    // ---------- JDK-009 ----------
    @Test
    void legacyBytecodeLibraries_areP0() {
        List<Finding> findings = pom("JDK-009", legacyPom("2.7.18", "1.8",
                "org.projectlombok:lombok:1.18.20", "com.alibaba:fastjson:1.2.83", "cglib:cglib:3.3.0", "org.ow2.asm:asm:7.1",
                "org.codehaus.groovy:groovy:3.0.9", "org.javassist:javassist:3.28.0-GA", "com.esotericsoftware:kryo:5.2.1",
                "net.bytebuddy:byte-buddy:1.12.19"));
        assertOnly(findings, "JDK-009", 8);
        assertEquals(Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("1.18.30"), findings.get(0).message());
        assertTrue(findings.get(3).message().contains("class files (major 65)"), findings.get(3).message());
        assertTrue(findings.get(5).message().contains("3.29"), findings.get(5).message());
    }

    @Test
    void lombokWithoutVersionUnderBoot2Parent_isP0AndUnderBoot3_isNotFlagged() {
        List<Finding> boot2 = pom("JDK-009", legacyPom("2.7.18", "1.8", "org.projectlombok:lombok"));
        assertOnly(boot2, "JDK-009", 1);
        assertTrue(boot2.get(0).message().contains("spring-boot-starter-parent 2.7.18"), boot2.get(0).message());
        assertNone(pom("JDK-009", legacyPom("3.2.12", "17", "org.projectlombok:lombok")));
    }

    @Test
    void propertyVersionsResolveAgainstThePomProperties() {
        String pom = legacyPom("3.2.12", "21", "org.projectlombok:lombok:${lombok.version}")
                .replace("<java.version>21</java.version>", "<java.version>21</java.version><lombok.version>1.18.20</lombok.version>");
        List<Finding> findings = pom("JDK-009", pom);
        assertOnly(findings, "JDK-009", 1);
        assertTrue(findings.get(0).message().contains("lombok:1.18.20"), findings.get(0).message());
        assertNone(pom("JDK-009", pom.replace("<lombok.version>1.18.20</lombok.version>", "<lombok.version>1.18.32</lombok.version>")));
        assertNone(pom("JDK-009", legacyPom("3.2.12", "21", "org.projectlombok:lombok:${lombok.version}")), "inherited property: version unknown, not reported");
    }

    @Test
    void currentLibraryVersions_areNotFlagged() {
        assertNone(pom("JDK-009", legacyPom("3.2.12", "21",
                "org.projectlombok:lombok:1.18.30", "org.projectlombok:lombok:1.18.34", "com.alibaba.fastjson2:fastjson2:2.0.47",
                "org.ow2.asm:asm:9.6", "org.ow2.asm:asm-commons:9.7.1", "org.codehaus.groovy:groovy:4.0.20",
                "org.javassist:javassist:3.29.0-GA", "org.javassist:javassist:3.30.2-GA", "com.esotericsoftware:kryo:5.4.0",
                "net.bytebuddy:byte-buddy:1.14.9", "org.springframework.boot:spring-boot-starter-web")));
    }

    // ---------- JDK-012 ----------
    @Test
    void javaxAnnotationImportsAndUsages_areP0() {
        List<Finding> findings = RuleTestKit.java("JDK-012", """
                package demo;
                import javax.annotation.PostConstruct;
                import javax.annotation.PreDestroy;
                import javax.annotation.Resource;
                import javax.annotation.Generated;
                import javax.annotation.Nullable;
                import javax.annotation.security.RolesAllowed;
                public class Sample {
                    @javax.annotation.Resource
                    private Object dataSource;
                    @PostConstruct
                    void init() {}
                }
                """);
        assertOnly(findings, "JDK-012", 7);
        assertEquals(List.of(2, 3, 4, 5, 6, 7, 9), lines(findings));
        assertEquals(Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("never invoked"), findings.get(0).message());
        assertTrue(findings.get(4).message().contains("jspecify"), findings.get(4).message());
        assertTrue(findings.get(3).message().contains("JEP 320"), findings.get(3).message());
    }

    @Test
    void jakartaAndJspecifyAnnotations_areNotFlagged() {
        assertNone(RuleTestKit.java("JDK-012", """
                package demo;
                import jakarta.annotation.PostConstruct;
                import jakarta.annotation.PreDestroy;
                import jakarta.annotation.Resource;
                import jakarta.annotation.Generated;
                import jakarta.annotation.security.RolesAllowed;
                import org.jspecify.annotations.Nullable;
                import javax.annotation.processing.Generated;
                public class Sample {
                    @Resource private Object dataSource;
                    @PostConstruct void init() {}
                }
                """));
    }

    @Test
    void javaxAnnotationApiAndJsr305Dependencies_areP1() {
        List<Finding> findings = pom("JDK-012", legacyPom("2.7.18", "1.8", "javax.annotation:javax.annotation-api:1.3.2", "com.google.code.findbugs:jsr305:3.0.2"));
        assertOnly(findings, "JDK-012", 2);
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(1).message().contains("jspecify"), findings.get(1).message());
        assertNone(pom("JDK-012", legacyPom("3.2.12", "17", "jakarta.annotation:jakarta.annotation-api:2.1.1", "org.jspecify:jspecify:1.0.0")));
    }

    // ---------- JDK-019 ----------
    @Test
    void sourceTarget18OldPluginsAndReleaseBelow17_areP1() {
        List<Finding> findings = pom("JDK-019", LEGACY_BUILD);
        assertOnly(findings, "JDK-019", 7);
        assertEquals(List.of(8, 9, 10, 14, 19, 20, 23), lines(findings));
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("pins the build to Java 8"), findings.get(0).message());
        assertTrue(findings.get(3).message().contains("maven-compiler-plugin 3.8.1"), findings.get(3).message());
        assertTrue(findings.get(6).message().contains("forked booter"), findings.get(6).message());
    }

    @Test
    void release21WithCurrentPlugins_isNotFlagged() {
        assertNone(pom("JDK-019", MODERN_BUILD));
    }

    @Test
    void unversionedPluginsUnderBoot2Parent_areFlaggedAsInherited() {
        String unversioned = legacyPom("2.7.18", "1.8").replace("</project>", """
                  <build>
                    <plugins>
                      <plugin>
                        <groupId>org.apache.maven.plugins</groupId>
                        <artifactId>maven-compiler-plugin</artifactId>
                      </plugin>
                      <plugin>
                        <groupId>org.apache.maven.plugins</groupId>
                        <artifactId>maven-surefire-plugin</artifactId>
                      </plugin>
                    </plugins>
                  </build>
                </project>
                """).replace("<properties><java.version>1.8</java.version></properties>", "");
        List<Finding> findings = pom("JDK-019", unversioned);
        assertOnly(findings, "JDK-019", 2);
        assertTrue(findings.get(0).message().contains("inherited from spring-boot-starter-parent 2.7.18"), findings.get(0).message());
        assertNone(pom("JDK-019", unversioned.replace("2.7.18", "3.2.12")));
    }

    @Test
    void pluginManagementVersionsAreUsedForUnversionedPlugins() {
        // 回归 S4：只写在 pluginManagement 里的 3.8.1 / 2.22.2 曾被漏报。
        String managedOnly = """
                <project>
                  <build>
                    <pluginManagement>
                      <plugins>
                        <plugin>
                          <groupId>org.apache.maven.plugins</groupId>
                          <artifactId>maven-compiler-plugin</artifactId>
                          <version>3.8.1</version>
                        </plugin>
                        <plugin>
                          <groupId>org.apache.maven.plugins</groupId>
                          <artifactId>maven-surefire-plugin</artifactId>
                          <version>2.22.2</version>
                        </plugin>
                      </plugins>
                    </pluginManagement>
                  </build>
                </project>
                """;
        List<Finding> managed = pom("JDK-019", managedOnly);
        assertOnly(managed, "JDK-019", 2);
        assertEquals(List.of(5, 10), lines(managed));
        assertTrue(managed.get(0).message().contains("3.8.1 (pluginManagement)"), managed.get(0).message());
        assertTrue(managed.get(1).message().contains("2.22.2 (pluginManagement)"), managed.get(1).message());

        String declaredWithoutVersion = managedOnly.replace("</build>", """
                      <plugins>
                        <plugin>
                          <groupId>org.apache.maven.plugins</groupId>
                          <artifactId>maven-compiler-plugin</artifactId>
                        </plugin>
                        <plugin>
                          <groupId>org.apache.maven.plugins</groupId>
                          <artifactId>maven-surefire-plugin</artifactId>
                        </plugin>
                      </plugins>
                    </build>""");
        List<Finding> referenced = pom("JDK-019", declaredWithoutVersion);
        assertOnly(referenced, "JDK-019", 2);
        assertEquals(List.of(5, 10), lines(referenced), "reported once at the pluginManagement version definition, not again at the unversioned plugin");

        String modern = managedOnly.replace("3.8.1", "3.13.0").replace("2.22.2", "3.5.3");
        assertNone(pom("JDK-019", modern));

        String placeholder = managedOnly.replace("3.8.1", "${compiler.version}").replace("2.22.2", "${surefire.version}");
        assertNone(pom("JDK-019", placeholder), "unresolved plugin placeholders are unknown, not false positives");
    }

    @Test
    void dockerBaseImagesBelowJdk21_areP1AndMismatchedBuild_isP0() {
        String dockerfile = """
                FROM maven:3.8-eclipse-temurin-11 AS build
                RUN mvn -B -q package -DskipTests
                FROM openjdk:8u212-jre-alpine
                COPY target/app.jar app.jar
                FROM alpine:3.16
                """;
        List<Finding> consistent = scan("JDK-019", file(DOCKERFILE, dockerfile), file(POM, legacyPom(null, "1.8")));
        assertOnly(consistent, "JDK-019", 2);
        assertEquals(List.of(1, 3), lines(consistent));
        assertEquals(Severity.P1, consistent.get(0).severity());
        assertEquals(Severity.P1, consistent.get(1).severity());

        List<Finding> mismatch = scan("JDK-019", file(DOCKERFILE, dockerfile), file(POM, MODERN_BUILD));
        assertOnly(mismatch, "JDK-019", 2);
        assertEquals(Severity.P0, mismatch.get(0).severity(), "a JDK 11 image cannot load release-21 classes");
        assertEquals(Severity.P0, mismatch.get(1).severity(), "a JDK 8 image cannot load release-21 classes");
        assertTrue(mismatch.get(1).message().contains("UnsupportedClassVersionError"), mismatch.get(1).message());
    }

    @Test
    void jdk21BaseImages_areNotFlagged() {
        assertNone(dockerfile("JDK-019", """
                FROM eclipse-temurin:21-jre
                COPY target/app.jar app.jar
                ENTRYPOINT ["java", "-jar", "app.jar"]
                """));
        assertNone(dockerfile("JDK-019", "FROM tomcat:11.0-jdk21-temurin\nFROM postgres:16\nFROM node:18\nFROM alpine:3.16\n"));
        List<Finding> tomcat17 = dockerfile("JDK-019", "FROM tomcat:10.1-jdk17-temurin\n");
        assertOnly(tomcat17, "JDK-019", 1);
        assertTrue(tomcat17.get(0).message().contains("pinned to JDK 17"), tomcat17.get(0).message());
    }

    @Test
    void commentedOutPropertiesAndPluginsNeverPinTheToolchain() {
        String pom = """
                <?xml version="1.0" encoding="UTF-8"?>
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <!--
                  <java.version>1.8</java.version>
                  <maven.compiler.source>1.8</maven.compiler.source>
                  <maven.compiler.target>1.8</maven.compiler.target>
                  -->
                  <properties>
                    <!-- <java.version>11</java.version> kept for the JDK 8 build agents -->
                    <java.version>17</java.version>
                    <!-- spring-boot-starter-web -->
                  </properties>
                  <build>
                    <plugins>
                      <!-- <plugin>
                        <artifactId>maven-compiler-plugin</artifactId>
                        <version>3.8.1</version>
                      </plugin> -->
                      <plugin>
                        <groupId>org.apache.maven.plugins</groupId>
                        <artifactId>maven-compiler-plugin</artifactId>
                        <version>3.13.0</version>
                      </plugin>
                    </plugins>
                  </build>
                </project>
                """;
        assertNone(pom("JDK-019", pom), "commented-out pins, starters and plugins are prose, not configuration");
        assertNone(pom("SB4-001", pom), "the XML comment mentioning spring-boot-starter-web is not a dependency");
    }

    @Test
    void realPinsAfterAndInsideCommentsKeepTheirExactLines() {
        String pom = """
                <project>
                  <!-- <java.version>1.8</java.version> -->
                  <properties>
                    <java.version>11</java.version> <!-- upgrade planned -->
                    <maven.compiler.target>1.8</maven.compiler.target><!--
                    <maven.compiler.source>1.8</maven.compiler.source>
                    --><maven.compiler.source>17</maven.compiler.source>
                  </properties>
                </project>
                """;
        List<Finding> findings = pom("JDK-019", pom);
        assertOnly(findings, "JDK-019", 3);
        assertEquals(List.of(4, 5, 7), lines(findings), "the live source/target/java.version elements fire (any value, the rule is about not using --release); the comment lines 2 and 6 stay silent");
        assertEquals("<java.version>11</java.version> <!-- upgrade planned -->", findings.get(0).snippet(), "snippets still quote the raw line");
        assertEquals("--><maven.compiler.source>17</maven.compiler.source>", findings.get(2).snippet(), "an element that reopens after a comment is live");
    }
}
