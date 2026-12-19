package io.quietstack.sb4.rules;

import io.quietstack.sb4.inventory.ProjectFacts;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import io.quietstack.sb4.source.SourceFile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.CATALOG;
import static io.quietstack.sb4.rules.RuleTestKit.GRADLE;
import static io.quietstack.sb4.rules.RuleTestKit.GRADLE_KTS;
import static io.quietstack.sb4.rules.RuleTestKit.MAIN_JAVA;
import static io.quietstack.sb4.rules.RuleTestKit.POM;
import static io.quietstack.sb4.rules.RuleTestKit.SETTINGS_KTS;
import static io.quietstack.sb4.rules.RuleTestKit.WRAPPER;
import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.facts;
import static io.quietstack.sb4.rules.RuleTestKit.file;
import static io.quietstack.sb4.rules.RuleTestKit.gradle;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static io.quietstack.sb4.rules.RuleTestKit.scan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The dependency and toolchain rules that were written for {@code pom.xml} fire with the same messages and
 * exact line numbers on Gradle Groovy and Kotlin DSL build files.
 */
class GradleBuildRulesTest {

    static final String BOOT_3_KOTLIN = """
            plugins {
                java
                id("org.springframework.boot") version "3.2.12"
            }
            dependencies {
                implementation("org.springframework.boot:spring-boot-starter-web")
                implementation("org.springframework.boot:spring-boot-starter-json")
                implementation("org.springframework.boot:spring-boot-starter-undertow")
                implementation("org.springframework.boot:spring-boot-starter-hateoas")
                implementation("org.springframework.boot:spring-boot-autoconfigure")
            }
            """;

    static final String BOOT_3_GROOVY = """
            plugins {
                id 'org.springframework.boot' version '3.2.12'
            }
            dependencies {
                implementation 'org.springframework.boot:spring-boot-starter-web'
                implementation('org.springframework.boot:spring-boot-starter-json') {
                    exclude group: 'org.springframework.boot', module: 'spring-boot-starter-tomcat'
                }
                implementation group: 'org.springframework.boot', name: 'spring-boot-starter-undertow', version: '3.2.12'
                implementation "org.springframework.boot:spring-boot-starter-hateoas"
                implementation "org.springframework.boot:spring-boot-autoconfigure"
            }
            """;

    @Test
    void starterRulesFireOnKotlinDslWithExactLines() {
        assertEquals(List.of(6), lines(gradle("SB4-001", GRADLE_KTS, BOOT_3_KOTLIN)));
        List<Finding> json = gradle("SB4-002", GRADLE_KTS, BOOT_3_KOTLIN);
        assertOnly(json, "SB4-002", 1);
        assertEquals(7, json.get(0).line());
        assertEquals(Severity.P1, json.get(0).severity());
        List<Finding> undertow = gradle("SB4-003", GRADLE_KTS, BOOT_3_KOTLIN);
        assertOnly(undertow, "SB4-003", 1);
        assertEquals(8, undertow.get(0).line());
        assertEquals(Severity.P0, undertow.get(0).severity());
        assertFalse(undertow.get(0).message().contains("profile"), "Gradle has no profiles");
        assertEquals("implementation(\"org.springframework.boot:spring-boot-starter-undertow\")", undertow.get(0).snippet());
        assertEquals(List.of(9), lines(gradle("SB4-004", GRADLE_KTS, BOOT_3_KOTLIN)));
        assertEquals(List.of(10), lines(gradle("SB4-034", GRADLE_KTS, BOOT_3_KOTLIN)));
    }

    @Test
    void starterRulesFireOnGroovyDslIncludingMapNotation() {
        assertEquals(List.of(5), lines(gradle("SB4-001", GRADLE, BOOT_3_GROOVY)));
        assertEquals(List.of(6), lines(gradle("SB4-002", GRADLE, BOOT_3_GROOVY)), "the exclude map is not mistaken for the dependency");
        List<Finding> undertow = gradle("SB4-003", GRADLE, BOOT_3_GROOVY);
        assertOnly(undertow, "SB4-003", 1);
        assertEquals(9, undertow.get(0).line());
        assertEquals(List.of(10), lines(gradle("SB4-004", GRADLE, BOOT_3_GROOVY)));
        assertEquals(List.of(11), lines(gradle("SB4-034", GRADLE, BOOT_3_GROOVY)));
    }

    @Test
    void boot4StartersAreNotFlagged() {
        String boot4 = """
                plugins {
                    id("org.springframework.boot") version "4.0.0"
                }
                dependencies {
                    implementation("org.springframework.boot:spring-boot-starter-webmvc")
                    implementation("org.springframework.boot:spring-boot-starter-jackson")
                    implementation("org.springframework.boot:spring-boot-jackson")
                    implementation("org.springframework.boot:spring-boot-starter-tomcat")
                }
                """;
        for (String rule : List.of("SB4-001", "SB4-002", "SB4-003", "SB4-004", "SB4-034")) {
            assertNone(gradle(rule, GRADLE_KTS, boot4), rule);
        }
    }

    static final String LEGACY_LIBS_KOTLIN = """
            plugins {
                java
                alias(libs.plugins.spring.boot)
            }
            val byteBuddyVersion = "1.12.19"
            dependencies {
                compileOnly(libs.lombok)
                implementation(libs.asm)
                implementation("net.bytebuddy:byte-buddy:$byteBuddyVersion")
                implementation("org.projectlombok:lombok:1.18.32")
                testImplementation("org.ow2.asm:asm:9.6")
                implementation("com.alibaba.fastjson2:fastjson2:2.0.47")
            }
            """;

    @Test
    void legacyBytecodeLibrariesResolveThroughAliasesPlaceholdersAndLiterals() {
        SourceFile fullCatalog = file(CATALOG, "[versions]\nboot = \"3.2.12\"\nasm = \"7.1\"\n\n[libraries]\n"
                + "lombok = \"org.projectlombok:lombok:1.18.20\"\nasm = { module = \"org.ow2.asm:asm\", version.ref = \"asm\" }\n\n"
                + "[plugins]\nspring-boot = { id = \"org.springframework.boot\", version.ref = \"boot\" }\n");
        List<Finding> findings = scan("JDK-009", file(GRADLE_KTS, LEGACY_LIBS_KOTLIN), fullCatalog);
        assertOnly(findings, "JDK-009", 3);
        assertEquals(List.of(7, 8, 9), lines(findings), "alias lines point at build.gradle.kts, not at the catalog");
        assertTrue(findings.get(0).message().contains("org.projectlombok:lombok:1.18.20"), findings.get(0).message());
        assertTrue(findings.get(1).message().contains("org.ow2.asm:asm:7.1"), findings.get(1).message());
        assertTrue(findings.get(2).message().contains("net.bytebuddy:byte-buddy:1.12.19"), findings.get(2).message());
        for (Finding finding : findings) {
            assertEquals(Severity.P0, finding.severity());
            assertEquals(GRADLE_KTS, finding.file());
        }
    }

    @Test
    void groovyPlaceholdersAndCurrentVersions() {
        String groovy = """
                plugins {
                    id 'org.springframework.boot' version '3.2.12'
                }
                ext.asmVersion = '7.1'
                ext.byteBuddy = '1.14.9'
                dependencies {
                    implementation "org.ow2.asm:asm:${asmVersion}"
                    implementation "net.bytebuddy:byte-buddy:$byteBuddy"
                    compileOnly 'org.projectlombok:lombok:1.18.30'
                    implementation 'org.codehaus.groovy:groovy:4.0.20'
                    implementation 'com.esotericsoftware:kryo-shaded:5.4.0'
                    annotationProcessor "org.javassist:javassist:${unknownProperty}"
                }
                """;
        SourceFile catalog = file(CATALOG, "[versions]\nboot = \"3.2.12\"\n[plugins]\nspring-boot = { id = \"org.springframework.boot\", version.ref = \"boot\" }\n");
        List<Finding> findings = scan("JDK-009", file(GRADLE, groovy), catalog);
        assertOnly(findings, "JDK-009", 1);
        assertEquals(7, findings.get(0).line());
        assertTrue(findings.get(0).message().contains("org.ow2.asm:asm:7.1"), findings.get(0).message());
    }

    @Test
    void unversionedLombokUnderBoot2GradlePlugin_isP0AndUnderBoot3_isNotFlagged() {
        String boot2 = """
                plugins {
                    id 'org.springframework.boot' version '2.7.18'
                }
                dependencies {
                    compileOnly 'org.projectlombok:lombok'
                }
                """;
        List<Finding> findings = gradle("JDK-009", GRADLE, boot2);
        assertOnly(findings, "JDK-009", 1);
        assertEquals(5, findings.get(0).line());
        assertEquals(Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("Spring Boot Gradle plugin 2.7.18"), findings.get(0).message());
        assertTrue(findings.get(0).message().contains("libs.versions.toml"), findings.get(0).message());
        assertNone(gradle("JDK-009", GRADLE, boot2.replace("2.7.18", "3.2.12")), "Boot 3 plugin manages a JDK 21-ready Lombok");

        String classpath = """
                buildscript {
                    dependencies {
                        classpath "org.springframework.boot:spring-boot-gradle-plugin:2.7.18"
                    }
                }
                apply plugin: 'org.springframework.boot'
                dependencies {
                    compileOnly 'org.projectlombok:lombok'
                }
                """;
        List<Finding> viaClasspath = gradle("JDK-009", GRADLE, classpath);
        assertOnly(viaClasspath, "JDK-009", 1);
        assertEquals(8, viaClasspath.get(0).line());
        assertTrue(viaClasspath.get(0).message().contains("Spring Boot Gradle plugin 2.7.18"), viaClasspath.get(0).message());
    }

    @Test
    void javaEeAndJavaxAnnotationArtifactsInGradle() {
        String kotlin = """
                plugins { java }
                dependencies {
                    implementation("javax.xml.bind:jaxb-api:2.2.11")
                    implementation("javax.xml.bind:jaxb-api:2.3.1")
                    implementation("javax.xml.soap:javax.xml.soap-api:1.4.0")
                    implementation("javax.annotation:javax.annotation-api:1.3.2")
                    implementation("com.google.code.findbugs:jsr305:3.0.2")
                    implementation("jakarta.annotation:jakarta.annotation-api:2.1.1")
                    implementation("jakarta.xml.bind:jakarta.xml.bind-api:4.0.2")
                }
                """;
        List<Finding> javaEe = gradle("JDK-003", GRADLE_KTS, kotlin);
        assertOnly(javaEe, "JDK-003", 3);
        assertEquals(List.of(3, 4, 5), lines(javaEe));
        assertEquals(Severity.P0, javaEe.get(0).severity(), "jaxb-api 2.2.11 predates the JDK 11-compatible line");
        assertEquals(Severity.P1, javaEe.get(1).severity());
        List<Finding> javax = gradle("JDK-012", GRADLE_KTS, kotlin);
        assertOnly(javax, "JDK-012", 2);
        assertEquals(List.of(6, 7), lines(javax));
        assertEquals(Severity.P1, javax.get(0).severity());
        assertTrue(javax.get(1).message().contains("jspecify"), javax.get(1).message());
    }

    @Test
    void gradleSourceCompatibilityToolchainAndWrapperPins() {
        String legacy = """
                plugins { java }
                sourceCompatibility = JavaVersion.VERSION_1_8
                targetCompatibility = JavaVersion.VERSION_1_8
                java {
                    toolchain {
                        languageVersion = JavaLanguageVersion.of(8)
                    }
                }
                kotlin {
                    jvmToolchain(8)
                }
                """;
        List<Finding> findings = gradle("JDK-019", GRADLE_KTS, legacy);
        assertOnly(findings, "JDK-019", 2);
        assertEquals(List.of(6, 10), lines(findings));
        assertTrue(findings.get(0).message().contains("languageVersion 8 pins the build to Java 8"), findings.get(0).message());
        assertEquals(Severity.P1, findings.get(0).severity());

        String noToolchain = """
                plugins { java }
                sourceCompatibility = '1.8'
                targetCompatibility = JavaVersion.VERSION_1_8
                """;
        List<Finding> sourceTarget = gradle("JDK-019", GRADLE, noToolchain);
        assertOnly(sourceTarget, "JDK-019", 2);
        assertEquals(List.of(2, 3), lines(sourceTarget));
        assertTrue(sourceTarget.get(0).message().startsWith("sourceCompatibility = '1.8' on a JDK 21/25 build"), sourceTarget.get(0).message());
        assertTrue(sourceTarget.get(0).message().contains("options.release.set(21)"), sourceTarget.get(0).message());

        String modern = """
                plugins { java }
                java {
                    toolchain {
                        languageVersion = JavaLanguageVersion.of(21)
                    }
                }
                kotlin {
                    jvmToolchain(17)
                }
                tasks.withType<JavaCompile> {
                    options.release.set(21)
                }
                """;
        assertNone(gradle("JDK-019", GRADLE_KTS, modern), "21 toolchain / release");
        assertNone(gradle("JDK-019", GRADLE, """
                sourceCompatibility = '1.8'
                tasks.withType(JavaCompile) { options.release = 21 }
                """), "release wins over sourceCompatibility in Gradle too");
        assertNone(gradle("JDK-019", GRADLE, "sourceCompatibility = JavaVersion.VERSION_17\ntargetCompatibility = JavaVersion.VERSION_17\n options.release.set(17)"));
    }

    @Test
    void gradleWrapperDistributionsBelowJdk21SupportAreP1() {
        List<Finding> old = scan("JDK-019", file(WRAPPER, "distributionUrl=https\\://services.gradle.org/distributions/gradle-7.6.4-all.zip\n"));
        assertOnly(old, "JDK-019", 1);
        assertEquals(Severity.P1, old.get(0).severity());
        assertTrue(old.get(0).message().contains("Gradle 8.5 is the first release that runs on JDK 21"), old.get(0).message());
        List<Finding> ancient = scan("JDK-019", file(WRAPPER, "distributionUrl=https\\://services.gradle.org/distributions/gradle-6.9-bin.zip\n"));
        assertOnly(ancient, "JDK-019", 1);
        assertTrue(ancient.get(0).message().contains("Gradle 7.3 is the first release that runs on JDK 17"), ancient.get(0).message());
        assertNone(scan("JDK-019", file(WRAPPER, "distributionUrl=https\\://services.gradle.org/distributions/gradle-8.5-bin.zip\n")));
        assertNone(scan("JDK-019", file(WRAPPER, "distributionUrl=https\\://services.gradle.org/distributions/gradle-9.1.0-all.zip\n")));
        assertNone(scan("JDK-019", file(WRAPPER, "distributionUrl=https\\://services.gradle.org/distributions/gradle-8.14.3-bin.zip\n")));
    }

    @Test
    void gradleFactsFlowIntoProjectFacts() {
        String build = """
                plugins {
                    java
                    alias(libs.plugins.spring.boot)
                }
                java {
                    toolchain {
                        languageVersion = JavaLanguageVersion.of(17)
                    }
                }
                dependencies {
                    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
                    implementation("com.fasterxml.jackson.core:jackson-databind")
                }
                """;
        ProjectFacts facts = facts(file(GRADLE_KTS, build), file(SETTINGS_KTS, "rootProject.name = \"orders\""),
                file(CATALOG, "[versions]\nboot = \"3.2.12\"\n[plugins]\nspring-boot = { id = \"org.springframework.boot\", version.ref = \"boot\" }\n"),
                file(WRAPPER, "distributionUrl=https\\://services.gradle.org/distributions/gradle-8.5-bin.zip\n"));
        assertTrue(facts.usesGradle());
        assertEquals("3.2.12", facts.bootParentVersion(), "the Boot plugin version is the Gradle counterpart of the Maven parent");
        assertEquals("17", facts.javaRelease());
        assertEquals(1, facts.moduleCount(), "settings, catalog and wrapper files are not modules");
        assertTrue(facts.compilerParametersEnabled(), "the Spring Boot Gradle plugin configures -parameters");
        assertTrue(facts.usesJdbc());
        assertTrue(facts.usesJackson());
        assertTrue(facts.hasDependency("com.fasterxml.jackson.core", "jackson-databind"));
        assertEquals(4, facts.buildFiles().size());
        assertNull(facts.pom("build.gradle.kts"));
        assertEquals("3.2.12", facts.gradle(GRADLE_KTS).springBootPlugin().version());
        assertEquals("8.5", facts.gradle(WRAPPER).gradleWrapperVersion());

        String applyFalse = "plugins { java; alias(libs.plugins.spring.boot) apply false }\n";
        SourceFile catalog = file(CATALOG, "[versions]\nboot = \"3.2.12\"\n[plugins]\nspring-boot = { id = \"org.springframework.boot\", version.ref = \"boot\" }\n");
        assertFalse(facts(file(GRADLE_KTS, applyFalse), catalog).compilerParametersEnabled(), "apply false does not configure the root project");
        assertTrue(facts(file(GRADLE_KTS, applyFalse + "tasks.withType<JavaCompile> { options.compilerArgs.add(\"-parameters\") }\n"), catalog).compilerParametersEnabled());
        assertEquals("unknown", facts(file(GRADLE_KTS, applyFalse), catalog).javaRelease());

        // SB4-032 reads the flag: a Boot Gradle project may omit explicit parameter names
        String controller = """
                package demo;
                import org.springframework.web.bind.annotation.GetMapping;
                import org.springframework.web.bind.annotation.RequestParam;
                public class Sample {
                    @GetMapping void list(@RequestParam String status) {}
                }
                """;
        assertNone(scan("SB4-032", file(MAIN_JAVA, controller), file(GRADLE_KTS, build), file(CATALOG, "[versions]\nboot = \"3.2.12\"\n[plugins]\nspring-boot = { id = \"org.springframework.boot\", version.ref = \"boot\" }\n")));
        List<Finding> unflagged = scan("SB4-032", file(MAIN_JAVA, controller), file(GRADLE_KTS, applyFalse), catalog);
        assertOnly(unflagged, "SB4-032", 1);
        assertNone(scan("SB4-032", file(MAIN_JAVA, controller), file(GRADLE_KTS, applyFalse + "tasks.withType<JavaCompile> { options.compilerArgs.add(\"-parameters\") }\n"), catalog));
    }

    @Test
    void mavenAndGradleBuildFilesCoexist() {
        ProjectFacts mixed = facts(file(POM, RuleTestKit.legacyPom("3.2.12", "17", "org.projectlombok:lombok:1.18.20")),
                file(GRADLE_KTS, "plugins { java }\ndependencies {\n    implementation(\"org.ow2.asm:asm:7.1\")\n}\n"));
        assertEquals(2, mixed.moduleCount());
        assertEquals("3.2.12", mixed.bootParentVersion(), "the Maven parent wins over a Gradle plugin version");
        assertEquals("17", mixed.javaRelease());
        List<Finding> asm = gradle("JDK-009", GRADLE_KTS, "dependencies {\n    implementation(\"org.ow2.asm:asm:7.1\")\n}");
        assertEquals(List.of(2), lines(asm));
        assertTrue(asm.get(0).message().contains("options.compilerArgs") || asm.get(0).message().contains("ASM 9.5"), asm.get(0).message());
        assertEquals(1, scan("JDK-009", file(POM, RuleTestKit.legacyPom("3.2.12", "17", "org.projectlombok:lombok:1.18.20"))).size());
    }
}
