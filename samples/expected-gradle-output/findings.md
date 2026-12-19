# Findings — samples/gradle-boot3-service

Sorted P0 → P1 → P2, then rule, file and line. Rule metadata (remediation, recipe) is repeated on every card.

### F-00001 · JDK-003 · P0 · jdk · `build.gradle.kts:48`

```java
implementation("javax.xml.bind:jaxb-api:2.2.11")
```

**Message.** javax.xml.bind:jaxb-api:2.2.11 — 2.2.11 predates the JDK 11-compatible 2.3 line; Java EE JAXB API: the JDK stopped shipping JAXB in 11 (JEP 320), so this jar needs a matching runtime (org.glassfish.jaxb:jaxb-runtime 2.3+) or the first marshal call fails with 'Implementation of JAXB-API has not been found'; for Boot 3/4 switch to jakarta.xml.bind:jakarta.xml.bind-api

**Remediation.** Add the Jakarta artifact for the API you keep (jakarta.xml.bind-api, jakarta.xml.ws-api, jakarta.activation-api) or migrate to the jakarta.* namespace for Boot 3/4; replace sun.misc.BASE64Encoder/Decoder with java.util.Base64 and com.sun.image.codec with ImageIO.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.4 h · **Ref.** https://openjdk.org/jeps/320

### F-00002 · JDK-009 · P0 · jdk · `build.gradle.kts:43`

```java
compileOnly(libs.lombok)
```

**Message.** org.projectlombok:lombok:1.18.20 — Lombok hooks javac internals: versions before 1.18.30 fail on JDK 21 (NoSuchFieldError on JCImport, 'Unable to load class file') — set lombok.version to 1.18.30 or later

**Remediation.** Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with `mvn dependency:tree` after the bump.

**Automation.** `org.openrewrite.maven.UpgradeDependencyVersion` · **Effort.** 0.5 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00003 · JDK-009 · P0 · jdk · `build.gradle.kts:44`

```java
implementation(libs.byte.buddy)
```

**Message.** net.bytebuddy:byte-buddy:1.12.19 — Byte Buddy 1.14.9 added Java 21 (class file 65) support; older versions fail Mockito, Hibernate and MockMvc with 'Java 21 (65) is not supported by the current version of Byte Buddy' — upgrade to 1.14.9 or later

**Remediation.** Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with `mvn dependency:tree` after the bump.

**Automation.** `org.openrewrite.maven.UpgradeDependencyVersion` · **Effort.** 0.5 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00004 · JDK-009 · P0 · jdk · `build.gradle.kts:45`

```java
implementation(libs.asm)
```

**Message.** org.ow2.asm:asm:7.1 — ASM 9.5 is the first release that parses Java 21 class files (major 65); older versions throw 'Unsupported class file major version 65' at runtime — upgrade to 9.6 or later

**Remediation.** Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with `mvn dependency:tree` after the bump.

**Automation.** `org.openrewrite.maven.UpgradeDependencyVersion` · **Effort.** 0.5 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00005 · JDK-012 · P0 · jdk · `src/main/java/com/example/shipping/ShippingApplication.java:3`

```java
import javax.annotation.PostConstruct;
```

**Message.** javax.annotation.PostConstruct: Boot 3+ processes only jakarta.annotation.PostConstruct — the javax variant compiles but the lifecycle callback is never invoked; switch the import to jakarta.annotation.PostConstruct

**Remediation.** Switch lifecycle and injection annotations to jakarta.annotation (Boot 3/4 manages jakarta.annotation-api): javax @PostConstruct/@PreDestroy are never invoked and javax @Resource fields stay null. Move JSR-305 nullness annotations to org.jspecify:jspecify (org.jspecify.annotations.Nullable) or Spring's own @Nullable.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.2 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide

### F-00006 · SB4-003 · P0 · starters · `build.gradle.kts:39`

```java
implementation("org.springframework.boot:spring-boot-starter-undertow") {
```

**Message.** spring-boot-starter-undertow does not exist in Boot 4; the dependency no longer resolves, so the Gradle build fails on the first dependency refresh

**Remediation.** Remove the Undertow starter and the Tomcat exclusion; stay on Tomcat (or move to Jetty). Delete Undertow*Customizer classes.

**Automation.** `io.quietstack.sb4recipes.sb4-starters` · **Effort.** 0.3 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00007 · SB4-008 · P0 · jackson · `src/main/java/com/example/shipping/config/JacksonConfig.java:5`

```java
import com.fasterxml.jackson.databind.ObjectMapper;
```

**Message.** Jackson 2 import com.fasterxml.jackson.databind.ObjectMapper moved to tools.jackson.databind.ObjectMapper

**Remediation.** Move the import to tools.jackson.* (annotations stay in com.fasterxml.jackson.annotation). java.time types are built into tools.jackson.databind; drop jackson-datatype-jsr310.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.05 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00008 · SB4-008 · P0 · jackson · `src/main/java/com/example/shipping/config/JacksonConfig.java:6`

```java
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
```

**Message.** Jackson 2 import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule is built into tools.jackson.databind (no separate module)

**Remediation.** Move the import to tools.jackson.* (annotations stay in com.fasterxml.jackson.annotation). java.time types are built into tools.jackson.databind; drop jackson-datatype-jsr310.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.05 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00009 · SB4-009 · P0 · jackson · `src/main/java/com/example/shipping/config/JacksonConfig.java:21`

```java
ObjectMapper mapper = new ObjectMapper();
```

**Message.** new ObjectMapper(): in Jackson 3 the mapper is immutable and constructed via JsonMapper.builder()

**Remediation.** Use JsonMapper.builder().build() (or JsonMapper.mapper() for defaults) and inject the Spring-managed JsonMapper instead of constructing one.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00010 · SB4-015 · P0 · testing · `src/test/java/com/example/shipping/ShippingApplicationTests.java:12`

```java
import org.springframework.boot.test.mock.mockito.MockBean;
```

**Message.** @MockBean was removed in Spring Boot 4; use @MockitoBean

**Remediation.** Replace with @MockitoBean (org.springframework.test.context.bean.override.mockito). name= maps to @MockitoBean(name=...); answer=/reset= semantics differ — use @MockitoBean with Mockito answers or reset attributes.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00011 · SB4-015 · P0 · testing · `src/test/java/com/example/shipping/ShippingApplicationTests.java:28`

```java
@MockBean
```

**Message.** @MockBean was removed in Spring Boot 4; use @MockitoBean

**Remediation.** Replace with @MockitoBean (org.springframework.test.context.bean.override.mockito). name= maps to @MockitoBean(name=...); answer=/reset= semantics differ — use @MockitoBean with Mockito answers or reset attributes.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00012 · SB4-017 · P0 · security · `src/main/java/com/example/shipping/config/SecurityConfig.java:16`

```java
.authorizeRequests()
```

**Message.** authorizeRequests() no longer exists in Spring Security 7; use authorizeHttpRequests(...)

**Remediation.** Use http.authorizeHttpRequests(a -> a.requestMatchers(...).authenticated()); the lambda DSL is the only DSL in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00013 · SB4-018 · P0 · security · `src/main/java/com/example/shipping/config/SecurityConfig.java:17`

```java
.antMatchers("/api/shipments/**").authenticated()
```

**Message.** antMatchers() no longer exists in Spring Security 7; use requestMatchers(...)

**Remediation.** Use requestMatchers("/path/**") (PathPattern semantics) and re-test trailing slash and /api vs /api/** matching with a MockMvc matrix.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00014 · SB4-018 · P0 · security · `src/main/java/com/example/shipping/config/SecurityConfig.java:18`

```java
.mvcMatchers("/actuator/**").hasRole("OPS")
```

**Message.** mvcMatchers() no longer exists in Spring Security 7; use requestMatchers(...)

**Remediation.** Use requestMatchers("/path/**") (PathPattern semantics) and re-test trailing slash and /api vs /api/** matching with a MockMvc matrix.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00015 · SB4-019 · P0 · security · `src/main/java/com/example/shipping/config/SecurityConfig.java:19`

```java
.and()
```

**Message.** and() no longer exists in Spring Security 7; chain configurers directly on HttpSecurity

**Remediation.** Split the chain: call each configurer on the HttpSecurity directly (http.csrf(c -> c.disable()).authorizeHttpRequests(...)); no and() in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00016 · SB4-019 · P0 · security · `src/main/java/com/example/shipping/config/SecurityConfig.java:20`

```java
.formLogin().and()
```

**Message.** and() no longer exists in Spring Security 7; chain configurers directly on HttpSecurity

**Remediation.** Split the chain: call each configurer on the HttpSecurity directly (http.csrf(c -> c.disable()).authorizeHttpRequests(...)); no and() in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00017 · SB4-019 · P0 · security · `src/main/java/com/example/shipping/config/SecurityConfig.java:21`

```java
.httpBasic().and()
```

**Message.** and() no longer exists in Spring Security 7; chain configurers directly on HttpSecurity

**Remediation.** Split the chain: call each configurer on the HttpSecurity directly (http.csrf(c -> c.disable()).authorizeHttpRequests(...)); no and() in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00018 · SB4-021 · P0 · security · `src/main/java/com/example/shipping/config/SecurityConfig.java:20`

```java
.formLogin().and()
```

**Message.** formLogin() (no-arg, for chaining) no longer exists in Spring Security 7; use formLogin(Customizer), e.g. formLogin(Customizer.withDefaults())

**Remediation.** Use the Customizer overload: csrf(AbstractHttpConfigurer::disable), httpBasic(Customizer.withDefaults()), formLogin(c -> c.loginPage("/login")).

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00019 · SB4-021 · P0 · security · `src/main/java/com/example/shipping/config/SecurityConfig.java:21`

```java
.httpBasic().and()
```

**Message.** httpBasic() (no-arg, for chaining) no longer exists in Spring Security 7; use httpBasic(Customizer), e.g. httpBasic(Customizer.withDefaults())

**Remediation.** Use the Customizer overload: csrf(AbstractHttpConfigurer::disable), httpBasic(Customizer.withDefaults()), formLogin(c -> c.loginPage("/login")).

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00020 · SB4-021 · P0 · security · `src/main/java/com/example/shipping/config/SecurityConfig.java:22`

```java
.csrf().disable();
```

**Message.** csrf() (no-arg, for chaining) no longer exists in Spring Security 7; use csrf(Customizer), e.g. csrf(Customizer.withDefaults())

**Remediation.** Use the Customizer overload: csrf(AbstractHttpConfigurer::disable), httpBasic(Customizer.withDefaults()), formLogin(c -> c.loginPage("/login")).

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00021 · JDK-007 · P1 · jdk · `src/main/java/com/example/shipping/ShippingApplication.java:18`

```java
private static final SimpleDateFormat LABEL_FORMAT = new SimpleDateFormat("yyyyMMdd");
```

**Message.** new SimpleDateFormat with the implicit default locale: since JDK 9 the default locale data is CLDR (JEP 252), so AM/PM markers, weekday and month names for the default (zh_CN) locale differ from the JDK 8 JRE data — pass Locale.ROOT for machine formats or use DateTimeFormatter.ofPattern(pattern, Locale.ROOT)

**Remediation.** For machine-readable output pass Locale.ROOT (SimpleDateFormat(pattern, Locale.ROOT), DateTimeFormatter.ofPattern(pattern, Locale.ROOT)); for zh_CN UI text pin the symbols explicitly (DateTimeFormatterBuilder.withLocale + DecimalFormatSymbols) and re-golden the expected strings, because JDK 8's JRE locale data and JDK 9+'s CLDR render AM/PM, weekday and month names differently.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/252

### F-00022 · JDK-007 · P1 · jdk · `src/main/java/com/example/shipping/service/ShipmentService.java:35`

```java
SimpleDateFormat dayFormat = new SimpleDateFormat("yyyy-MM-dd");
```

**Message.** new SimpleDateFormat with the implicit default locale: since JDK 9 the default locale data is CLDR (JEP 252), so AM/PM markers, weekday and month names for the default (zh_CN) locale differ from the JDK 8 JRE data — pass Locale.ROOT for machine formats or use DateTimeFormatter.ofPattern(pattern, Locale.ROOT)

**Remediation.** For machine-readable output pass Locale.ROOT (SimpleDateFormat(pattern, Locale.ROOT), DateTimeFormatter.ofPattern(pattern, Locale.ROOT)); for zh_CN UI text pin the symbols explicitly (DateTimeFormatterBuilder.withLocale + DecimalFormatSymbols) and re-golden the expected strings, because JDK 8's JRE locale data and JDK 9+'s CLDR render AM/PM, weekday and month names differently.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/252

### F-00023 · JDK-012 · P1 · jdk · `build.gradle.kts:49`

```java
implementation("javax.annotation:javax.annotation-api:1.3.2")
```

**Message.** javax.annotation:javax.annotation-api is only needed while javax.annotation imports remain: it is not managed by Boot 3/4 and it hides the lifecycle trap (javax @PostConstruct is never invoked) — replace with jakarta.annotation:jakarta.annotation-api

**Remediation.** Switch lifecycle and injection annotations to jakarta.annotation (Boot 3/4 manages jakarta.annotation-api): javax @PostConstruct/@PreDestroy are never invoked and javax @Resource fields stay null. Move JSR-305 nullness annotations to org.jspecify:jspecify (org.jspecify.annotations.Nullable) or Spring's own @Nullable.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.2 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide

### F-00024 · JDK-012 · P1 · jdk · `build.gradle.kts:50`

```java
implementation("com.google.code.findbugs:jsr305:3.0.2")
```

**Message.** com.google.code.findbugs:jsr305 carries javax.annotation.Nullable/Nonnull with no Jakarta successor — migrate usages to org.jspecify:jspecify and drop the dependency

**Remediation.** Switch lifecycle and injection annotations to jakarta.annotation (Boot 3/4 manages jakarta.annotation-api): javax @PostConstruct/@PreDestroy are never invoked and javax @Resource fields stay null. Move JSR-305 nullness annotations to org.jspecify:jspecify (org.jspecify.annotations.Nullable) or Spring's own @Nullable.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.2 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide

### F-00025 · JDK-013 · P1 · jdk · `Dockerfile:13`

```java
ENV JAVA_OPTS="-Xmx512m -XX:+UseZGC"
```

**Message.** hardcoded -Xmx512m in a container launch file ignores the cgroup memory limit (OOM-kill when the limit is lower, unused memory when it is higher): no -XX:MaxRAMPercentage found in any Dockerfile, script or manifest — use -XX:MaxRAMPercentage=75.0

**Remediation.** Drop UseCGroupMemoryLimitForHeap (cgroup limits are honoured automatically since JDK 10). Replace a fixed -Xmx with -XX:MaxRAMPercentage=75.0 so the heap follows the container memory limit; keep -Xms unset unless the workload needs it.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00026 · JDK-017 · P1 · jdk · `Dockerfile:13`

```java
ENV JAVA_OPTS="-Xmx512m -XX:+UseZGC"
```

**Message.** -XX:+UseZGC without -XX:+ZGenerational: JDK 21 runs non-generational ZGC (JEP 439) while JDK 23+ runs generational (JEP 474, the only mode since JDK 24), so the same script yields different heap behaviour per JDK — add -XX:+ZGenerational for JDK 21 and drop it once the fleet is on 24+

**Remediation.** Pin the mode for the fleet: JDK 21 needs -XX:+UseZGC -XX:+ZGenerational (JEP 439), JDK 23+ defaults to generational (JEP 474) and JDK 24+ ignores the flag with a warning (JEP 490). Remove -XX:-ZGenerational and keep the flag set identical across environments.

**Automation.** manual · **Effort.** 0.1 h · **Ref.** https://openjdk.org/jeps/490

### F-00027 · JDK-019 · P1 · jdk · `Dockerfile:2`

```java
FROM gradle:8.5-jdk17 AS build
```

**Message.** base image gradle:8.5-jdk17 is pinned to JDK 17: the JDK 21/25 upgrade needs a JDK 21+ base image — switch to eclipse-temurin:21-jre (or 25-jre, or your vendor's equivalent) in the same change as the compiler release

**Remediation.** Set <maven.compiler.release>21</maven.compiler.release> (or java.version 21) instead of source/target so javac guards API usage with --release (JEP 247); in Gradle use a 21 toolchain or options.release.set(21) instead of sourceCompatibility; pin maven-compiler-plugin 3.13+ and maven-surefire-plugin 3.2+ (Boot 3/4 manage them); run Gradle 8.5+ on JDK 21; move every Dockerfile base image to a JDK 21+ tag.

**Automation.** `org.openrewrite.java.migrate.UpgradeToJava21` · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/247

### F-00028 · JDK-019 · P1 · jdk · `Dockerfile:8`

```java
FROM eclipse-temurin:17-jre
```

**Message.** base image eclipse-temurin:17-jre is pinned to JDK 17: the JDK 21/25 upgrade needs a JDK 21+ base image — switch to eclipse-temurin:21-jre (or 25-jre, or your vendor's equivalent) in the same change as the compiler release

**Remediation.** Set <maven.compiler.release>21</maven.compiler.release> (or java.version 21) instead of source/target so javac guards API usage with --release (JEP 247); in Gradle use a 21 toolchain or options.release.set(21) instead of sourceCompatibility; pin maven-compiler-plugin 3.13+ and maven-surefire-plugin 3.2+ (Boot 3/4 manage them); run Gradle 8.5+ on JDK 21; move every Dockerfile base image to a JDK 21+ tag.

**Automation.** `org.openrewrite.java.migrate.UpgradeToJava21` · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/247

### F-00029 · SB4-001 · P1 · starters · `build.gradle.kts:32`

```java
implementation("org.springframework.boot:spring-boot-starter-web")
```

**Message.** spring-boot-starter-web is deprecated in Boot 4; the MVC starter is now spring-boot-starter-webmvc

**Remediation.** Replace the artifactId with spring-boot-starter-webmvc (keep exclusions as they are).

**Automation.** `io.quietstack.sb4recipes.sb4-starters` · **Effort.** 0.1 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00030 · SB4-002 · P1 · starters · `build.gradle.kts:33`

```java
implementation("org.springframework.boot:spring-boot-starter-json")
```

**Message.** spring-boot-starter-json is deprecated in Boot 4; the Jackson starter is now spring-boot-starter-jackson

**Remediation.** Replace the artifactId with spring-boot-starter-jackson; it brings Jackson 3 (tools.jackson.*).

**Automation.** `io.quietstack.sb4recipes.sb4-starters` · **Effort.** 0.1 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00031 · SB4-007 · P1 · starters · `src/main/java/com/example/shipping/config/JacksonConfig.java:7`

```java
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
```

**Message.** Import of org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer moved to org.springframework.boot.jackson.autoconfigure.Jackson2ObjectMapperBuilderCustomizer

**Remediation.** Re-target the import to the module package (org.springframework.boot.<tech>.autoconfigure) and depend on spring-boot-<tech> instead of spring-boot-autoconfigure.

**Automation.** `org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00032 · SB4-010 · P1 · jackson · `src/main/java/com/example/shipping/config/JacksonConfig.java:7`

```java
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
```

**Message.** Jackson2ObjectMapperBuilderCustomizer is Jackson 2-only in Spring Framework 7; use the Jackson 3 counterpart (JsonMapper / JacksonJsonHttpMessageConverter)

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00033 · SB4-010 · P1 · jackson · `src/main/java/com/example/shipping/config/JacksonConfig.java:15`

```java
public Jackson2ObjectMapperBuilderCustomizer timezoneCustomizer() {
```

**Message.** Jackson2ObjectMapperBuilderCustomizer is Jackson 2-only in Spring Framework 7; use the Jackson 3 counterpart (JsonMapper / JacksonJsonHttpMessageConverter)

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00034 · SB4-010 · P1 · jackson · `src/main/java/com/example/shipping/config/JacksonConfig.java:20`

```java
public ObjectMapper legacyObjectMapper() {
```

**Message.** @Bean method 'legacyObjectMapper' returns a Jackson 2 ObjectMapper; Boot 4 expects a tools.jackson.databind.json.JsonMapper bean

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00035 · SB4-011 · P1 · jackson · `src/main/java/com/example/shipping/config/JacksonConfig.java:22`

```java
mapper.registerModule(new JavaTimeModule());
```

**Message.** JavaTimeModule is unnecessary in Jackson 3: java.time (de)serialization lives in tools.jackson.databind

**Remediation.** Delete the registerModule(new JavaTimeModule()) call and the com.fasterxml.jackson.datatype:jackson-datatype-jsr310 dependency; register only third-party modules through JsonMapper.builder().

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00036 · SB4-012 · P1 · jackson · `src/main/resources/application.yml:1`

```java
server:
```

**Message.** No explicit spring.jackson.mapper.sort-properties-alphabetically: Jackson 3 serializes properties alphabetically (Jackson 2 kept declaration order); verify JSON contracts or pin the order

**Remediation.** Add golden-file JSON contract tests for public DTOs, pin the order with @JsonPropertyOrder, or set spring.jackson.mapper.sort-properties-alphabetically=false during the transition.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00037 · SB4-013 · P1 · jackson · `src/main/java/com/example/shipping/config/JacksonConfig.java:22`

```java
mapper.registerModule(new JavaTimeModule());
```

**Message.** ObjectMapper.registerModule() no longer exists in Jackson 3 (the mapper is immutable); configure through JsonMapper.builder()

**Remediation.** Move every configuration call to JsonMapper.builder() (enable/disable/addModule/...) and build the mapper once; inject the resulting JsonMapper.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00038 · SB4-024 · P1 · jakarta · `src/main/java/com/example/shipping/ShippingApplication.java:3`

```java
import javax.annotation.PostConstruct;
```

**Message.** Java EE import javax.annotation.PostConstruct — switch to jakarta.annotation.PostConstruct (Jakarta EE 11 baseline)

**Remediation.** Move to the jakarta.* equivalent (jakarta.servlet, jakarta.validation, jakarta.persistence, jakarta.annotation); if the file compiles today it is dead code — delete it.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.1 h · **Ref.** https://jakarta.ee/specifications/11/

### F-00039 · SB4-027 · P1 · properties · `src/main/resources/application.yml:3`

```java
max-http-header-size: 16KB
```

**Message.** Property server.max-http-header-size moved to server.max-http-request-header-size in Boot 4 (silently ignored at the old key)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00040 · SB4-027 · P1 · properties · `src/main/resources/application.yml:29`

```java
static-path-pattern: /static/**
```

**Message.** Property spring.mvc.static-path-pattern moved to spring.web.resources.static-path-pattern in Boot 4 (silently ignored at the old key)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00041 · SB4-027 · P1 · properties · `src/main/resources/application.yml:33`

```java
max-age: 3600
```

**Message.** Property spring.resources.cache.cachecontrol.max-age moved to spring.web.resources.cache.cachecontrol.max-age in Boot 4 (silently ignored at the old key)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00042 · SB4-028 · P1 · virtual-threads · `src/main/resources/application.yml:18`

```java
maximum-pool-size: 4
```

**Message.** maximum-pool-size=4 with virtual threads enabled: the pool is the bottleneck; size it to database capacity and bulkhead database-bound work

**Remediation.** Size the pool deliberately: spring.datasource.hikari.maximum-pool-size to the database capacity, tune connection-timeout, and bulkhead database-bound work (spring.task.execution.simple.concurrency-limit or a Semaphore). JDK 24+ removed carrier pinning, so the pool is now the first bottleneck.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/491

### F-00043 · SB4-030 · P1 · virtual-threads · `src/main/java/com/example/shipping/ShippingApplication.java:18`

```java
private static final SimpleDateFormat LABEL_FORMAT = new SimpleDateFormat("yyyyMMdd");
```

**Message.** Shared static SimpleDateFormat/DecimalFormat is not thread-safe; with virtual threads the per-thread-instance fix becomes a memory cost — use DateTimeFormatter (immutable)

**Remediation.** Remove ThreadLocal state in finally blocks (or use ScopedValue on Java 25, JEP 506), propagate MDC with a TaskDecorator/ContextSnapshot, replace static SimpleDateFormats with DateTimeFormatter, and avoid MODE_INHERITABLETHREADLOCAL with pooled executors.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/506

### F-00044 · SB4-034 · P1 · starters · `build.gradle.kts:37`

```java
implementation("org.springframework.boot:spring-boot-autoconfigure")
```

**Message.** spring-boot-autoconfigure is no longer a monolithic jar in Boot 4; declare the specific spring-boot-<tech> module

**Remediation.** Depend on the specific spring-boot-<tech> module(s) you use (spring-boot-jackson, spring-boot-jdbc, ...) instead of spring-boot-autoconfigure.

**Automation.** `org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0` · **Effort.** 0.3 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00045 · JDK-018 · P2 · jdk · `src/main/java/com/example/shipping/ShippingApplication.java:18`

```java
private static final SimpleDateFormat LABEL_FORMAT = new SimpleDateFormat("yyyyMMdd");
```

**Message.** static SimpleDateFormat is shared by every thread; the class is not synchronized, so concurrent format() calls corrupt the output — DateTimeFormatter is immutable, or keep a ThreadLocal<SimpleDateFormat>

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00046 · JDK-018 · P2 · jdk · `src/main/java/com/example/shipping/ShippingApplication.java:26`

```java
System.out.println("shipping service up at " + LABEL_FORMAT.format(new Date()) + " / " + Instant.now());
```

**Message.** java.util.Date is mutable and bound to the default time zone: its accessors and toString() depend on the platform zone, and JDK 9+ ships newer tzdb/CLDR data than JDK 8 — use Instant (machine timestamps) or LocalDateTime/ZonedDateTime (java.time)

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00047 · JDK-018 · P2 · jdk · `src/main/java/com/example/shipping/service/ShipmentService.java:36`

```java
String label = dayFormat.format(new Date());
```

**Message.** java.util.Date is mutable and bound to the default time zone: its accessors and toString() depend on the platform zone, and JDK 9+ ships newer tzdb/CLDR data than JDK 8 — use Instant (machine timestamps) or LocalDateTime/ZonedDateTime (java.time)

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00048 · SB4-026 · P2 · persistence · `src/main/resources/application.yml:23`

```java
dialect: org.hibernate.dialect.PostgreSQLDialect
```

**Message.** Property spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect has no effect with Hibernate 7; remove it

**Remediation.** Delete the property: Hibernate 7 detects the dialect itself and the generator-mapping/JTA keys are ignored.

**Automation.** `io.quietstack.sb4recipes.sb4-hibernate-7` · **Effort.** 0.1 h · **Ref.** https://hibernate.org/orm/documentation/

### F-00049 · SB4-031 · P2 · virtual-threads · `src/main/resources/application.yml:27`

```java
size: 8
```

**Message.** spring.task.execution.pool.size is ignored when virtual threads are enabled; use spring.task.execution.simple.concurrency-limit (or ...scheduling.simple.concurrency-limit) to bound concurrency

**Remediation.** For I/O-bound tasks use Executors.newVirtualThreadPerTaskExecutor() or set spring.task.execution.simple.concurrency-limit; keep platform pools only for CPU-bound work and document why.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://docs.spring.io/spring-boot/how-to/concurrency.html

