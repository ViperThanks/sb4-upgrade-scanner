package io.quietstack.sb4.inventory;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PomParserTest {

    private static final String POM = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
              <modelVersion>4.0.0</modelVersion>
              <parent>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-starter-parent</artifactId>
                <version>3.2.12</version>
                <relativePath/>
              </parent>
              <groupId>demo</groupId>
              <artifactId>demo-app</artifactId>
              <version>1.0.0</version>
              <packaging>jar</packaging>
              <properties>
                <java.version>17</java.version>
                <demo.version>2.0</demo.version>
              </properties>
              <modules>
                <module>api</module>
              </modules>
              <dependencyManagement>
                <dependencies>
                  <dependency>
                    <groupId>org.springframework.boot</groupId>
                    <artifactId>spring-boot-dependencies</artifactId>
                    <version>3.2.12</version>
                    <type>pom</type>
                    <scope>import</scope>
                  </dependency>
                </dependencies>
              </dependencyManagement>
              <dependencies>
                <dependency>
                  <groupId>org.springframework.boot</groupId>
                  <artifactId>spring-boot-starter-web</artifactId>
                  <exclusions>
                    <exclusion>
                      <groupId>org.springframework.boot</groupId>
                      <artifactId>spring-boot-starter-tomcat</artifactId>
                    </exclusion>
                  </exclusions>
                </dependency>
                <dependency>
                  <groupId>com.example</groupId>
                  <artifactId>lib-a</artifactId>
                  <version>${demo.version}</version>
                  <scope>test</scope>
                </dependency>
              </dependencies>
              <profiles>
                <profile>
                  <id>undertow</id>
                  <dependencies>
                    <dependency>
                      <groupId>org.springframework.boot</groupId>
                      <artifactId>spring-boot-starter-undertow</artifactId>
                    </dependency>
                  </dependencies>
                </profile>
              </profiles>
              <build>
                <plugins>
                  <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-compiler-plugin</artifactId>
                    <version>3.13.0</version>
                    <configuration>
                      <release>17</release>
                      <parameters>true</parameters>
                    </configuration>
                  </plugin>
                </plugins>
              </build>
            </project>
            """;

    @Test
    void parsesParentPropertiesDependenciesPluginsAndModules() {
        PomModel pom = PomParser.parse("pom.xml", POM);
        assertNotNull(pom.parent());
        assertEquals("org.springframework.boot:spring-boot-starter-parent", pom.parent().coordinates());
        assertEquals("3.2.12", pom.parent().version());
        assertEquals(5, pom.parent().line());
        assertEquals("17", pom.properties().get("java.version"));
        assertEquals("2.0", pom.properties().get("demo.version"));
        assertEquals(java.util.List.of("api"), pom.modules());
        // dependencyManagement import + 2 dependencies + 1 profile dependency; exclusions are not dependencies
        assertEquals(4, pom.dependencies().size());
        Dependency web = pom.dependencies().get(1);
        assertEquals("spring-boot-starter-web", web.artifactId());
        assertEquals("org.springframework.boot", web.groupId());
        assertNull(web.version());
        assertEquals(34, web.line());
        assertFalse(web.inProfile());
        Dependency lib = pom.dependencies().get(2);
        assertEquals("${demo.version}", lib.version());
        assertEquals("test", lib.scope());
        assertTrue(lib.isTestScope());
        Dependency undertow = pom.dependencies().get(3);
        assertTrue(undertow.inProfile());
        assertEquals(1, pom.plugins().size());
        BuildPlugin compiler = pom.plugins().get(0);
        assertEquals("maven-compiler-plugin", compiler.artifactId());
        assertEquals("3.13.0", compiler.version());
        assertEquals("17", compiler.configuration().get("release"));
        assertEquals("true", compiler.configuration().get("parameters"));
    }

    @Test
    void pluginManagementPluginsAreParsedAsManagedAndPluginDependenciesAreIgnored() {
        String pom = """
                <project>
                  <dependencies>
                    <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-web</artifactId></dependency>
                  </dependencies>
                  <build>
                    <pluginManagement>
                      <plugins>
                        <plugin>
                          <groupId>org.apache.maven.plugins</groupId>
                          <artifactId>maven-compiler-plugin</artifactId>
                          <version>3.13.0</version>
                          <configuration><release>21</release><parameters>true</parameters></configuration>
                        </plugin>
                      </plugins>
                    </pluginManagement>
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
        PomModel model = PomParser.parse("pom.xml", pom);
        assertEquals(1, model.dependencies().size(), "only the real project dependency; plugin dependencies are not project dependencies");
        assertEquals("spring-boot-starter-web", model.dependencies().get(0).artifactId());
        assertEquals(2, model.plugins().size());
        BuildPlugin compiler = model.plugins().get(0);
        assertEquals("maven-compiler-plugin", compiler.artifactId());
        assertTrue(compiler.managed());
        assertEquals("3.13.0", compiler.version());
        assertEquals("21", compiler.configuration().get("release"));
        assertEquals("true", compiler.configuration().get("parameters"));
        BuildPlugin jaxbPlugin = model.plugins().get(1);
        assertEquals("jaxb2-maven-plugin", jaxbPlugin.artifactId());
        assertFalse(jaxbPlugin.managed());
    }

    @Test
    void malformedPomYieldsEmptyModelInsteadOfThrowing() {
        PomModel pom = PomParser.parse("broken/pom.xml", "<project><dependencies><dependency><artifactId>x</artifactId></dependency></dependencies>");
        assertNull(pom.parent());
        assertTrue(pom.dependencies().isEmpty());
        assertEquals("jar", pom.packaging());
    }

    @Test
    void externalEntitiesAreNotResolved() {
        String hostile = """
                <?xml version="1.0"?>
                <!DOCTYPE project [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <project><artifactId>&xxe;</artifactId></project>
                """;
        PomModel pom = PomParser.parse("pom.xml", hostile);
        assertTrue(pom.dependencies().isEmpty());
    }

    @Test
    void projectFactsDeriveBootParentParametersAndVirtualThreadSettings() {
        java.util.List<ConfigEntry> config = java.util.List.of(
                new ConfigEntry("src/main/resources/application.yml", "spring.threads.virtual.enabled", "true", 4),
                new ConfigEntry("src/main/resources/application.yml", "spring.datasource.hikari.maximum-pool-size", "20", 9));
        ProjectFacts facts = new ProjectFacts(java.util.List.of(PomParser.parse("pom.xml", POM)), config,
                java.util.Set.of("org.springframework.jdbc.core.JdbcTemplate"), 3, 100, "src/main/resources/application.yml");
        assertEquals("3.2.12", facts.bootParentVersion());
        assertTrue(facts.compilerParametersEnabled());
        assertTrue(facts.virtualThreadsEnabled());
        assertEquals(20, facts.hikariMaximumPoolSize());
        assertFalse(facts.hikariAllowPoolSuspension());
        assertTrue(facts.usesJdbc());
        assertFalse(facts.usesJackson());
        assertEquals("17", facts.javaRelease());
        assertEquals(1, facts.moduleCount());
        assertTrue(facts.hasDependency("org.springframework.boot", "spring-boot-starter-undertow"));
        assertFalse(facts.hasArtifact("json-path"));
    }

    @Test
    void bootParentAloneEnablesParametersFlag() {
        ProjectFacts facts = new ProjectFacts(java.util.List.of(PomParser.parse("pom.xml", POM.replace("<parameters>true</parameters>", ""))),
                java.util.List.of(), java.util.Set.of(), 0, 0, null);
        assertTrue(facts.compilerParametersEnabled(), "spring-boot-starter-parent configures <parameters>true</parameters>");
        assertEquals("unknown", new ProjectFacts(java.util.List.of(), java.util.List.of(), java.util.Set.of(), 0, 0, null).javaRelease());
    }
}
