package io.quietstack.sb4.inventory;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.quietstack.sb4.source.BuildScriptText;
import io.quietstack.sb4.source.SourceFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Gradle build-file reader: Kotlin and Groovy DSL, version catalog, placeholders, toolchain pins, line numbers. */
class GradleParserTest {
    static final Path ROOT = Path.of("").toAbsolutePath().normalize();

    static SourceFile file(String path, String text) {
        return SourceFile.of(ROOT, path, text);
    }

    static final String KOTLIN = """
            plugins {
                java
                id("org.springframework.boot") version "3.2.12"
                id("io.spring.dependency-management") version "1.1.4"
            }
            group = "com.example"

            java {
                toolchain {
                    languageVersion = JavaLanguageVersion.of(17)
                }
            }

            val jsonPathVersion = "2.9.0"

            dependencies {
                implementation("org.springframework.boot:spring-boot-starter-web")
                implementation("org.springframework.boot:spring-boot-starter-undertow") {
                    exclude(group = "org.springframework.boot", module = "spring-boot-starter-tomcat")
                }
                implementation(group = "javax.xml.bind", name = "jaxb-api", version = "2.2.11")
                compileOnly "org.projectlombok:lombok:1.18.20"
                testImplementation("com.jayway.jsonpath:json-path:$jsonPathVersion")
                runtimeOnly("org.postgresql:postgresql")
                // implementation("com.example:commented-out:1.0")
                implementation(
                    "org.javassist:javassist:3.28.0-GA"
                )
                implementation files("libs/local.jar")
                implementation(project(":core"))
            }
            """;

    @Test
    void kotlinDslPluginsDependenciesAndToolchainKeepTheirLineNumbers() {
        GradleModel model = GradleParser.parse(file("build.gradle.kts", KOTLIN), VersionCatalog.EMPTY);
        assertEquals(List.of("org.springframework.boot", "io.spring.dependency-management"), model.plugins().stream().map(BuildPlugin::artifactId).toList());
        assertEquals("3.2.12", model.springBootPlugin().version());
        assertEquals(3, model.springBootPlugin().line());
        assertTrue(model.springBootPluginApplied());
        assertFalse(model.isSettings());
        assertTrue(model.isBuildScript());

        assertEquals(List.of(
                        "org.springframework.boot:spring-boot-starter-web", "org.springframework.boot:spring-boot-starter-undertow",
                        "javax.xml.bind:jaxb-api", "org.projectlombok:lombok", "com.jayway.jsonpath:json-path",
                        "org.postgresql:postgresql", "org.javassist:javassist"),
                model.dependencies().stream().map(Dependency::coordinates).toList());
        assertEquals(List.of(17, 18, 21, 22, 23, 24, 27), model.dependencies().stream().map(Dependency::line).toList(),
                "multi-line calls point at the string literal, never at the commented-out or project/files() notations");
        Dependency jaxb = model.dependencies().get(2);
        assertEquals("2.2.11", jaxb.version());
        assertEquals("implementation", jaxb.scope());
        Dependency jsonPath = model.dependencies().get(4);
        assertEquals("2.9.0", jsonPath.version(), "$placeholder resolves against val declarations of the same file");
        assertTrue(jsonPath.isTestScope());
        assertEquals("2.9.0", model.properties().get("jsonPathVersion"));
        assertNull(model.dependencies().get(0).version(), "versions managed by the Boot plugin stay null");
        assertEquals("17", model.javaRelease());
        assertEquals(1, model.toolchainPins().size());
        assertEquals(GradleModel.PinKind.RELEASE, model.toolchainPins().get(0).kind());
        assertEquals(10, model.toolchainPins().get(0).line());
    }

    static final String GROOVY = """
            buildscript {
                repositories { mavenCentral() }
                dependencies {
                    classpath "org.springframework.boot:spring-boot-gradle-plugin:2.7.18"
                }
            }
            apply plugin: 'java'
            apply plugin: 'org.springframework.boot'

            ext.lombokVersion = '1.18.20'
            def asmVersion = '7.1'
            bootVersion = '3.2.12'

            sourceCompatibility = '1.8'
            targetCompatibility = JavaVersion.VERSION_1_8

            repositories { mavenCentral() }

            dependencies {
                implementation 'org.springframework.boot:spring-boot-starter-web'
                implementation('org.springframework.boot:spring-boot-starter-json') { exclude group: 'org.springframework.boot', module: 'spring-boot-starter-tomcat' }
                compileOnly "org.projectlombok:lombok:$lombokVersion"
                annotationProcessor "org.ow2.asm:asm:${asmVersion}"
                testImplementation "org.springframework.boot:spring-boot-starter-test:$bootVersion"
                runtimeOnly 'mysql:mysql-connector-java:8.0.33'
                implementation group: 'javax.xml.soap', name: 'javax.xml.soap-api', version: '1.4.0'
            }

            tasks.withType(JavaCompile) {
                options.compilerArgs << '-parameters'
            }
            """;

    @Test
    void groovyDslVariantsBuildscriptClasspathAndPins() {
        GradleModel model = GradleParser.parse(file("service/build.gradle", GROOVY), VersionCatalog.EMPTY);
        assertEquals(2, model.plugins().size(), "apply plugin declarations");
        assertEquals("org.springframework.boot", model.springBootPlugin().artifactId());
        assertEquals(8, model.springBootPlugin().line());
        // the buildscript classpath supplies the version when no plugins block does
        assertEquals("2.7.18", model.springBootPlugin().version());
        assertTrue(model.springBootPluginApplied());
        assertEquals("java", model.plugins().get(0).artifactId());

        assertEquals(List.of(
                        "org.springframework.boot:spring-boot-starter-web", "org.springframework.boot:spring-boot-starter-json",
                        "org.projectlombok:lombok", "org.ow2.asm:asm", "org.springframework.boot:spring-boot-starter-test",
                        "mysql:mysql-connector-java", "javax.xml.soap:javax.xml.soap-api"),
                model.dependencies().stream().map(Dependency::coordinates).toList());
        assertEquals("1.18.20", model.dependencies().get(2).version());
        assertEquals("7.1", model.dependencies().get(3).version(), "${ext} placeholders resolve");
        assertEquals("3.2.12", model.dependencies().get(4).version(), "plain script-level variables resolve");
        assertEquals("1.4.0", model.dependencies().get(6).version());
        assertEquals(26, model.dependencies().get(6).line(), "map notation points at the group:");
        assertEquals("implementation", model.dependencies().get(6).scope(), "Groovy map notation without parentheses still names the configuration");
        assertEquals("compileOnly", model.dependencies().get(2).scope());

        assertEquals(2, model.toolchainPins().size());
        assertEquals(GradleModel.PinKind.SOURCE_TARGET, model.toolchainPins().get(0).kind());
        assertEquals("'1.8'", model.toolchainPins().get(0).value());
        assertEquals(14, model.toolchainPins().get(0).line());
        assertEquals(15, model.toolchainPins().get(1).line());
        assertEquals(30, model.parametersLine(), "-parameters via compilerArgs is recognised");
        assertEquals("8", model.javaRelease(), "without release/toolchain the sourceCompatibility is the Java level");
    }

    static final String CATALOG = """
            [versions]
            boot = "3.2.12"
            asm = "7.1"

            [libraries]
            spring-boot-starter-web = { module = "org.springframework.boot:spring-boot-starter-web", version.ref = "boot" }
            lombok = "org.projectlombok:lombok:1.18.20"
            asm = { group = "org.ow2.asm", name = "asm", version.ref = "asm" }
            jsr310 = { module = "com.fasterxml.jackson.datatype:jackson-datatype-jsr310" }

            [plugins]
            spring-boot = { id = "org.springframework.boot", version.ref = "boot" }
            dependency-management = "io.spring.dependency-management:1.1.4"

            [bundles]
            boot = ["spring-boot-starter-web"]
            """;

    @Test
    void versionCatalogAliasesResolveToCoordinatesAndPluginVersions() {
        VersionCatalog catalog = VersionCatalog.parse("gradle/libs.versions.toml", file("gradle/libs.versions.toml", CATALOG).lines());
        assertEquals(Map.of("boot", "3.2.12", "asm", "7.1"), catalog.versions());
        assertEquals(new VersionCatalog.Library("org.springframework.boot", "spring-boot-starter-web", "3.2.12"), catalog.library("spring.boot.starter.web"),
                "dots and dashes are interchangeable in aliases");
        assertEquals(new VersionCatalog.Library("org.projectlombok", "lombok", "1.18.20"), catalog.library("lombok"));
        assertEquals(new VersionCatalog.Library("org.ow2.asm", "asm", "7.1"), catalog.library("asm"));
        assertEquals(new VersionCatalog.Library("com.fasterxml.jackson.datatype", "jackson-datatype-jsr310", null), catalog.library("jsr310"));
        assertEquals(new VersionCatalog.PluginDeclaration("org.springframework.boot", "3.2.12"), catalog.plugin("spring.boot"));
        assertEquals(new VersionCatalog.PluginDeclaration("io.spring.dependency-management", "1.1.4"), catalog.plugin("dependency-management"));
        assertNull(catalog.plugin("lombok"));
        assertNull(catalog.library("missing"));

        String build = """
                plugins {
                    java
                    alias(libs.plugins.spring.boot)
                    alias(libs.plugins.dependency.management) apply false
                }
                dependencies {
                    implementation(libs.spring.boot.starter.web)
                    implementation(libs.lombok)
                    implementation(libs.asm)
                    implementation(libs.bundles.boot)
                    implementation(libs.jsr310)
                }
                """;
        GradleModel model = GradleParser.parse(file("build.gradle.kts", build), catalog);
        assertEquals("org.springframework.boot", model.springBootPlugin().artifactId());
        assertEquals("3.2.12", model.springBootPlugin().version(), "version.ref resolves through [versions]");
        assertEquals(3, model.springBootPlugin().line());
        assertTrue(model.springBootPluginApplied());
        assertEquals(2, model.plugins().size());
        assertTrue(model.plugins().get(1).isApplyFalse());
        assertEquals("io.spring.dependency-management", model.plugins().get(1).artifactId());
        assertEquals(List.of("org.springframework.boot:spring-boot-starter-web", "org.projectlombok:lombok", "org.ow2.asm:asm",
                        "com.fasterxml.jackson.datatype:jackson-datatype-jsr310"),
                model.dependencies().stream().map(Dependency::coordinates).toList(), "bundles are not dependencies");
        assertEquals("3.2.12", model.dependencies().get(0).version());
        assertNull(model.dependencies().get(3).version());
        assertEquals(List.of(7, 8, 9, 11), model.dependencies().stream().map(Dependency::line).toList());
        assertEquals("3.2.12", model.properties().get("boot"), "catalog versions are visible as placeholders");
    }

    @Test
    void settingsDeclarationsAndWrapperProperties() {
        String settings = """
                pluginManagement {
                    plugins {
                        id("org.springframework.boot") version "3.2.12" apply false
                        id "io.spring.dependency-management" version "1.1.4"
                    }
                }
                rootProject.name = "orders"
                """;
        GradleModel model = GradleParser.parse(file("settings.gradle.kts", settings), VersionCatalog.EMPTY);
        assertTrue(model.isSettings());
        assertEquals("3.2.12", model.springBootPlugin().version());
        assertEquals(3, model.springBootPlugin().line());
        assertTrue(model.springBootPlugin().isApplyFalse());
        assertFalse(model.springBootPluginApplied(), "a settings declaration alone does not apply the plugin to the root project");
        assertEquals("1.1.4", model.plugins().get(1).version());
        assertTrue(model.plugins().get(1).isApplyFalse(), "settings declarations never count as applied");
        assertTrue(model.dependencies().isEmpty(), "rootProject.name is not a dependency");

        GradleModel wrapper = GradleParser.parse(file("gradle/wrapper/gradle-wrapper.properties",
                "distributionBase=GRADLE_USER_HOME\ndistributionUrl=https\\://services.gradle.org/distributions/gradle-7.6.4-all.zip\n"),
                VersionCatalog.EMPTY);
        assertTrue(wrapper.isWrapperProperties());
        assertFalse(wrapper.isBuildScript());
        assertEquals("7.6.4", wrapper.gradleWrapperVersion());
        assertEquals(2, wrapper.toolchainPins().get(0).line());
        assertTrue(wrapper.dependencies().isEmpty());
        assertTrue(GradleModel.compareGradleVersion("8.14.3", 8, 5) > 0, "8.14 is newer than 8.5");
        assertTrue(GradleModel.compareGradleVersion("8.5", 8, 5) == 0);
        assertTrue(GradleModel.compareGradleVersion("7.6.4", 8, 5) < 0);
        assertTrue(GradleModel.compareGradleVersion("9", 8, 5) > 0);
    }

    @Test
    void commentsAreStrippedButStringsSurvive() {
        assertEquals(List.of("implementation \"g:a:1\" ", "x = \"http://example.com\" ", " implementation(\"x:y:1\")",
                        "", " implementation(\"a:b:2\")", "implementation 'c:d' "),
                BuildScriptText.gradle(List.of("implementation \"g:a:1\" // trailing", "x = \"http://example.com\" // url stays",
                        "/* one-line block */ implementation(\"x:y:1\")", "/* multi", "line */ implementation(\"a:b:2\")",
                        "implementation 'c:d' /* inline */")));
        assertEquals(List.of("a = \"b\" ", ""), BuildScriptText.toml(List.of("a = \"b\" # comment", "# hash only")));
        assertEquals(List.of("def query = \"\"\"", "", "implementation(\"real:dep:2.0\")", "implementation(\"real:dep:2.0\") "),
                BuildScriptText.gradle(List.of("def query = \"\"\"", " not a comment: implementation(\"x:y:1\")", "\"\"\"implementation(\"real:dep:2.0\")",
                        "implementation(\"real:dep:2.0\") // real")),
                "a multi-line string never yields code; slash comments inside strings are kept");
        GradleModel tomlOnly = GradleParser.parse(file("gradle/libs.versions.toml", CATALOG), VersionCatalog.EMPTY);
        assertTrue(tomlOnly.dependencies().isEmpty(), "catalog entries are reported where they are used, not in the toml");
        assertTrue(tomlOnly.plugins().isEmpty());
        assertFalse(tomlOnly.isBuildScript());

        String tripleQuoted = "def query = \"\"\"\n not a comment: implementation(\"x:y:1\")\n\"\"\"\nimplementation(\"real:dep:2.0\") // real\n";
        GradleModel model = GradleParser.parse(file("build.gradle", tripleQuoted), VersionCatalog.EMPTY);
        assertEquals(List.of("real:dep"), model.dependencies().stream().map(Dependency::coordinates).toList());
    }

    @Test
    void majorVersionExpressions() {
        assertEquals(8, GradleParser.majorOf("JavaVersion.VERSION_1_8"));
        assertEquals(17, GradleParser.majorOf("JavaVersion.VERSION_17"));
        assertEquals(11, GradleParser.majorOf("'11'"));
        assertEquals(8, GradleParser.majorOf("\"1.8\""));
        assertEquals(21, GradleParser.majorOf("21"));
        assertEquals(11, GradleParser.majorOf("JavaVersion.toVersion(\"11\")"));
        assertNull(GradleParser.majorOf("someProperty"));
        assertEquals("g", GradleParser.coordinates("g:a:v")[0]);
        assertEquals("v", GradleParser.coordinates("g:a:v:classifier@jar")[2]);
        assertNull(GradleParser.coordinates("libs/local.jar"));
        assertNull(GradleParser.coordinates("project(':core')"));
    }

    @Test
    void stringAssignmentsAndHelperCallsAreNotDependencies() {
        String build = """
                val undertow = "org.springframework.boot:spring-boot-starter-undertow:3.2.12"
                def web = 'org.springframework.boot:spring-boot-starter-web:3.2.12'
                var hateoas = "org.springframework.boot:spring-boot-starter-hateoas:3.2.12"
                ext.json = 'org.springframework.boot:spring-boot-starter-json:3.2.12'
                extra { coordinates = "org.springframework.boot:spring-boot-starter-data-jpa:3.2.12" }
                coordinates = "org.springframework.boot:spring-boot-starter-actuator:3.2.12"
                dependencies {
                    implementation files("libs/local.jar")
                    implementation(project(":core"))
                    implementation("org.springframework.boot:spring-boot-starter-undertow")
                    implementation("org.springframework.boot:spring-boot-starter-json") { exclude(group = "org.springframework.boot", name = "spring-boot-starter-tomcat") }
                    implementation("org.springframework.boot:spring-boot-starter-web") {
                        exclude(group = "org.springframework.boot", module = "spring-boot-starter-tomcat")
                    }
                }
                """;
        GradleModel model = GradleParser.parse(file("build.gradle.kts", build), VersionCatalog.EMPTY);
        assertEquals(List.of("org.springframework.boot:spring-boot-starter-undertow", "org.springframework.boot:spring-boot-starter-json",
                        "org.springframework.boot:spring-boot-starter-web"),
                model.dependencies().stream().map(Dependency::coordinates).toList(),
                "val/def/var/ext/extra/plain assignments and files()/project() calls are not dependencies, and an exclude() map is not the dependency");
        assertEquals(List.of(10, 11, 12), model.dependencies().stream().map(Dependency::line).toList());
    }

    @Test
    void multiLineCallsResolveStringAliasAndNamedArgumentNotations() {
        VersionCatalog catalog = VersionCatalog.parse("gradle/libs.versions.toml", file("gradle/libs.versions.toml", """
                [versions]
                boot = "3.2.12"
                json-path = "2.9.0"

                [libraries]
                spring-boot_starter-undertow = { module = "org.springframework.boot:spring-boot-starter-undertow", version.ref = "boot" }
                lombok = "org.projectlombok:lombok:1.18.20"
                """).lines());
        String kotlin = """
                plugins { java }
                dependencies {
                    implementation(
                        "org.springframework.boot:spring-boot-starter-hateoas"
                    )
                    implementation(
                        libs.spring.boot.starter.undertow
                    ) {
                        exclude(group = "org.springframework.boot", module = "spring-boot-starter-tomcat")
                    }
                    implementation(
                        group = "org.springframework.boot",
                        name = "spring-boot-starter-web",
                        version = "3.2.12"
                    )
                    testImplementation(
                        "com.jayway.jsonpath:json-path:$jsonPathVersion",
                    )
                    compileOnly(
                        libs.lombok
                    )
                    implementation(
                        platform("org.springframework.boot:spring-boot-dependencies:3.2.12")
                    )

                    runtimeOnly("org.postgresql:postgresql")
                }
                val jsonPathVersion = "2.9.0"
                """;
        GradleModel model = GradleParser.parse(file("build.gradle.kts", kotlin), catalog);
        assertEquals(List.of("org.springframework.boot:spring-boot-starter-hateoas", "org.springframework.boot:spring-boot-starter-undertow",
                        "org.springframework.boot:spring-boot-starter-web", "com.jayway.jsonpath:json-path", "org.projectlombok:lombok",
                        "org.postgresql:postgresql"),
                model.dependencies().stream().map(Dependency::coordinates).toList(), "platform(...) is a BOM import, not a dependency");
        assertEquals(List.of(4, 7, 12, 17, 20, 26), model.dependencies().stream().map(Dependency::line).toList(),
                "each dependency points at the line carrying its coordinate, alias or group; the blank line ends the call before the one-line runtimeOnly");
        assertEquals("3.2.12", model.dependencies().get(1).version(), "the underscore/dash alias resolves through the catalog and version.ref");
        assertEquals("3.2.12", model.dependencies().get(2).version());
        assertEquals("2.9.0", model.dependencies().get(3).version());
        assertEquals("testImplementation", model.dependencies().get(3).scope());
        assertEquals("1.18.20", model.dependencies().get(4).version());

        String groovy = """
                dependencies {
                    implementation(
                        'org.springframework.boot:spring-boot-starter-hateoas'
                    )
                    implementation(
                        libs.lombok
                    )
                    implementation(
                        group: 'mysql',
                        name: 'mysql-connector-java',
                        version: '8.0.33'
                    )
                }
                """;
        GradleModel groovyModel = GradleParser.parse(file("build.gradle", groovy), catalog);
        assertEquals(List.of("org.springframework.boot:spring-boot-starter-hateoas", "org.projectlombok:lombok", "mysql:mysql-connector-java"),
                groovyModel.dependencies().stream().map(Dependency::coordinates).toList());
        assertEquals(List.of(3, 6, 9), groovyModel.dependencies().stream().map(Dependency::line).toList(), "Groovy map notation points at group:");
        assertEquals("8.0.33", groovyModel.dependencies().get(2).version());
    }

    @Test
    void catalogAliasesTreatDashesUnderscoresAndDotsAlike() {
        VersionCatalog catalog = VersionCatalog.parse("gradle/libs.versions.toml", file("gradle/libs.versions.toml", """
                [versions]
                boot = "3.2.12"
                [libraries]
                spring-boot-starter-web = "org.springframework.boot:spring-boot-starter-web:3.2.12"
                spring_boot_starter_json = { module = "org.springframework.boot:spring-boot-starter-json", version.ref = "boot" }
                "spring.boot.starter.data-jpa" = "org.springframework.boot:spring-boot-starter-data-jpa:3.2.12"
                spring-boot_starter.test = "org.springframework.boot:spring-boot-starter-test:3.2.12"
                [plugins]
                spring_boot = { id = "org.springframework.boot", version.ref = "boot" }
                """).lines());
        assertEquals(new VersionCatalog.Library("org.springframework.boot", "spring-boot-starter-web", "3.2.12"), catalog.library("spring.boot.starter.web"));
        assertEquals(new VersionCatalog.Library("org.springframework.boot", "spring-boot-starter-json", "3.2.12"), catalog.library("spring.boot.starter.json"),
                "spring_boot_starter_json is accessed as libs.spring.boot.starter.json");
        assertEquals(new VersionCatalog.Library("org.springframework.boot", "spring-boot-starter-data-jpa", "3.2.12"), catalog.library("spring.boot.starter.data.jpa"),
                "a quoted dotted alias is accessed verbatim");
        assertEquals(new VersionCatalog.Library("org.springframework.boot", "spring-boot-starter-test", "3.2.12"), catalog.library("spring.boot.starter.test"),
                "mixed separators in the catalog key resolve the same accessor");
        assertEquals(new VersionCatalog.Library("org.springframework.boot", "spring-boot-starter-web", "3.2.12"), catalog.library("spring-boot-starter-web"),
                "the raw alias is accepted too");
        assertEquals(new VersionCatalog.Library("org.springframework.boot", "spring-boot-starter-json", "3.2.12"), catalog.library("spring-boot-starter-json"),
                "dash form of an underscore alias");
        assertEquals(new VersionCatalog.Library("org.springframework.boot", "spring-boot-starter-json", "3.2.12"), catalog.library("spring_boot_starter_json"),
                "underscore form as written in the catalog");
        assertEquals("spring.boot.starter.web", VersionCatalog.normalize("spring-boot-starter-web"));
        assertEquals("spring.boot.starter.web", VersionCatalog.normalize("spring_boot_starter_web"));
        assertNull(catalog.library("spring.boot.starter.missing"));
        assertNull(catalog.library("spring.boot.starter"), "a namespace prefix is not an alias");
        assertEquals(new VersionCatalog.PluginDeclaration("org.springframework.boot", "3.2.12"), catalog.plugin("spring.boot"), "plugin aliases normalise the same way");
        assertEquals(new VersionCatalog.PluginDeclaration("org.springframework.boot", "3.2.12"), catalog.plugin("spring-boot"));
        assertNull(catalog.plugin("spring.bootx"));

        String build = """
                plugins {
                    java
                    alias(libs.plugins.spring.boot)
                }
                dependencies {
                    implementation(libs.spring.boot.starter.web)
                    implementation(libs.spring.boot.starter.json)
                    implementation(libs.spring.boot.starter.data.jpa)
                    implementation libs.spring.boot.starter.web
                    implementation(libs.spring.boot.starter.test)
                }
                """;
        GradleModel model = GradleParser.parse(file("build.gradle.kts", build), catalog);
        assertEquals("org.springframework.boot", model.springBootPlugin().artifactId());
        assertEquals("3.2.12", model.springBootPlugin().version());
        assertEquals(List.of("org.springframework.boot:spring-boot-starter-web", "org.springframework.boot:spring-boot-starter-json",
                        "org.springframework.boot:spring-boot-starter-data-jpa", "org.springframework.boot:spring-boot-starter-web",
                        "org.springframework.boot:spring-boot-starter-test"),
                model.dependencies().stream().map(Dependency::coordinates).toList());
        assertEquals(List.of(6, 7, 8, 9, 10), model.dependencies().stream().map(Dependency::line).toList());
    }

    @Test
    void overflowingToolchainVersionIsTreatedAsUnknown() {
        // 回归 S3：jvmToolchain/JavaLanguageVersion 溢出曾抛 NumberFormatException 并中止整扫。
        assertNull(GradleParser.majorOf("VERSION_1_99999999999"));
        assertNull(GradleParser.majorOf("JavaLanguageVersion.of(99999999999)"));
        assertNull(GradleParser.majorOf("'99999999999'"));
        GradleModel model = GradleParser.parse(file("build.gradle.kts",
                "java { toolchain { languageVersion = JavaLanguageVersion.of(99999999999) } }\n"), VersionCatalog.EMPTY);
        assertNull(model.javaRelease());
    }

}
