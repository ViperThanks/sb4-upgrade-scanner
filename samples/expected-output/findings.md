# Findings — samples/boot32-vulnerable

Sorted P0 → P1 → P2, then rule, file and line. Rule metadata (remediation, recipe) is repeated on every card.

### F-00001 · SB4-003 · P0 · starters · `pom.xml:87`

```java
<dependency>
```

**Message.** spring-boot-starter-undertow does not exist in Boot 4 (profile); the dependency no longer resolves, so any build activating this profile fails

**Remediation.** Remove the Undertow starter and the Tomcat exclusion; stay on Tomcat (or move to Jetty). Delete Undertow*Customizer classes.

**Automation.** `io.quietstack.sb4recipes.sb4-starters` · **Effort.** 0.3 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00002 · SB4-008 · P0 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:4`

```java
import com.fasterxml.jackson.databind.DeserializationFeature;
```

**Message.** Jackson 2 import com.fasterxml.jackson.databind.DeserializationFeature moved to tools.jackson.databind.DeserializationFeature

**Remediation.** Move the import to tools.jackson.* (annotations stay in com.fasterxml.jackson.annotation). java.time types are built into tools.jackson.databind; drop jackson-datatype-jsr310.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.05 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00003 · SB4-008 · P0 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:5`

```java
import com.fasterxml.jackson.databind.ObjectMapper;
```

**Message.** Jackson 2 import com.fasterxml.jackson.databind.ObjectMapper moved to tools.jackson.databind.ObjectMapper

**Remediation.** Move the import to tools.jackson.* (annotations stay in com.fasterxml.jackson.annotation). java.time types are built into tools.jackson.databind; drop jackson-datatype-jsr310.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.05 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00004 · SB4-008 · P0 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:6`

```java
import com.fasterxml.jackson.databind.SerializationFeature;
```

**Message.** Jackson 2 import com.fasterxml.jackson.databind.SerializationFeature moved to tools.jackson.databind.SerializationFeature

**Remediation.** Move the import to tools.jackson.* (annotations stay in com.fasterxml.jackson.annotation). java.time types are built into tools.jackson.databind; drop jackson-datatype-jsr310.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.05 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00005 · SB4-008 · P0 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:7`

```java
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
```

**Message.** Jackson 2 import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule is built into tools.jackson.databind (no separate module)

**Remediation.** Move the import to tools.jackson.* (annotations stay in com.fasterxml.jackson.annotation). java.time types are built into tools.jackson.databind; drop jackson-datatype-jsr310.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.05 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00006 · SB4-008 · P0 · jackson · `src/main/java/com/example/orders/service/InventoryClient.java:3`

```java
import com.fasterxml.jackson.core.JsonProcessingException;
```

**Message.** Jackson 2 import com.fasterxml.jackson.core.JsonProcessingException moved to tools.jackson.core.JsonProcessingException

**Remediation.** Move the import to tools.jackson.* (annotations stay in com.fasterxml.jackson.annotation). java.time types are built into tools.jackson.databind; drop jackson-datatype-jsr310.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.05 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00007 · SB4-008 · P0 · jackson · `src/main/java/com/example/orders/service/InventoryClient.java:4`

```java
import com.fasterxml.jackson.databind.JsonNode;
```

**Message.** Jackson 2 import com.fasterxml.jackson.databind.JsonNode moved to tools.jackson.databind.JsonNode

**Remediation.** Move the import to tools.jackson.* (annotations stay in com.fasterxml.jackson.annotation). java.time types are built into tools.jackson.databind; drop jackson-datatype-jsr310.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.05 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00008 · SB4-008 · P0 · jackson · `src/main/java/com/example/orders/web/OrderController.java:4`

```java
import com.fasterxml.jackson.core.JsonProcessingException;
```

**Message.** Jackson 2 import com.fasterxml.jackson.core.JsonProcessingException moved to tools.jackson.core.JsonProcessingException

**Remediation.** Move the import to tools.jackson.* (annotations stay in com.fasterxml.jackson.annotation). java.time types are built into tools.jackson.databind; drop jackson-datatype-jsr310.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.05 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00009 · SB4-009 · P0 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:26`

```java
ObjectMapper mapper = new ObjectMapper();
```

**Message.** new ObjectMapper(): in Jackson 3 the mapper is immutable and constructed via JsonMapper.builder()

**Remediation.** Use JsonMapper.builder().build() (or JsonMapper.mapper() for defaults) and inject the Spring-managed JsonMapper instead of constructing one.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00010 · SB4-015 · P0 · testing · `src/test/java/com/example/orders/OrdersApplicationTests.java:10`

```java
import org.springframework.boot.test.mock.mockito.MockBean;
```

**Message.** @MockBean was removed in Spring Boot 4; use @MockitoBean

**Remediation.** Replace with @MockitoBean (org.springframework.test.context.bean.override.mockito). name= maps to @MockitoBean(name=...); answer=/reset= semantics differ — use @MockitoBean with Mockito answers or reset attributes.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00011 · SB4-015 · P0 · testing · `src/test/java/com/example/orders/OrdersApplicationTests.java:22`

```java
@MockBean
```

**Message.** @MockBean was removed in Spring Boot 4; use @MockitoBean

**Remediation.** Replace with @MockitoBean (org.springframework.test.context.bean.override.mockito). name= maps to @MockitoBean(name=...); answer=/reset= semantics differ — use @MockitoBean with Mockito answers or reset attributes.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00012 · SB4-015 · P0 · testing · `src/test/java/com/example/orders/OrdersApplicationTests.java:25`

```java
@MockBean(name = "reportRepository")
```

**Message.** @MockBean was removed in Spring Boot 4; use @MockitoBean (attributes 'name = "reportRepository"' need manual mapping)

**Remediation.** Replace with @MockitoBean (org.springframework.test.context.bean.override.mockito). name= maps to @MockitoBean(name=...); answer=/reset= semantics differ — use @MockitoBean with Mockito answers or reset attributes.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00013 · SB4-015 · P0 · testing · `src/test/java/com/example/orders/web/OrderControllerIT.java:7`

```java
import org.springframework.boot.test.mock.mockito.MockBean;
```

**Message.** @MockBean was removed in Spring Boot 4; use @MockitoBean

**Remediation.** Replace with @MockitoBean (org.springframework.test.context.bean.override.mockito). name= maps to @MockitoBean(name=...); answer=/reset= semantics differ — use @MockitoBean with Mockito answers or reset attributes.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00014 · SB4-015 · P0 · testing · `src/test/java/com/example/orders/web/OrderControllerIT.java:15`

```java
@MockBean
```

**Message.** @MockBean was removed in Spring Boot 4; use @MockitoBean

**Remediation.** Replace with @MockitoBean (org.springframework.test.context.bean.override.mockito). name= maps to @MockitoBean(name=...); answer=/reset= semantics differ — use @MockitoBean with Mockito answers or reset attributes.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00015 · SB4-016 · P0 · testing · `src/test/java/com/example/orders/OrdersApplicationTests.java:11`

```java
import org.springframework.boot.test.mock.mockito.SpyBean;
```

**Message.** @SpyBean was removed in Spring Boot 4; use @MockitoSpyBean

**Remediation.** Replace with @MockitoSpyBean (org.springframework.test.context.bean.override.mockito); it always wraps a real bean, so @SpyBean on types without a bean must become @SpyBean from Mockito.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00016 · SB4-016 · P0 · testing · `src/test/java/com/example/orders/OrdersApplicationTests.java:28`

```java
@SpyBean
```

**Message.** @SpyBean was removed in Spring Boot 4; use @MockitoSpyBean

**Remediation.** Replace with @MockitoSpyBean (org.springframework.test.context.bean.override.mockito); it always wraps a real bean, so @SpyBean on types without a bean must become @SpyBean from Mockito.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00017 · SB4-017 · P0 · security · `src/main/java/com/example/orders/config/ApiSecurityConfig.java:18`

```java
.authorizeRequests()
```

**Message.** authorizeRequests() no longer exists in Spring Security 7; use authorizeHttpRequests(...)

**Remediation.** Use http.authorizeHttpRequests(a -> a.requestMatchers(...).authenticated()); the lambda DSL is the only DSL in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00018 · SB4-017 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:21`

```java
http.authorizeRequests()
```

**Message.** authorizeRequests() no longer exists in Spring Security 7; use authorizeHttpRequests(...)

**Remediation.** Use http.authorizeHttpRequests(a -> a.requestMatchers(...).authenticated()); the lambda DSL is the only DSL in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00019 · SB4-018 · P0 · security · `src/main/java/com/example/orders/config/ApiSecurityConfig.java:19`

```java
.antMatchers("/api/public/**").permitAll()
```

**Message.** antMatchers() no longer exists in Spring Security 7; use requestMatchers(...)

**Remediation.** Use requestMatchers("/path/**") (PathPattern semantics) and re-test trailing slash and /api vs /api/** matching with a MockMvc matrix.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00020 · SB4-018 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:22`

```java
.antMatchers("/api/admin/**").hasRole("ADMIN")
```

**Message.** antMatchers() no longer exists in Spring Security 7; use requestMatchers(...)

**Remediation.** Use requestMatchers("/path/**") (PathPattern semantics) and re-test trailing slash and /api vs /api/** matching with a MockMvc matrix.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00021 · SB4-018 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:23`

```java
.mvcMatchers("/public/**").permitAll()
```

**Message.** mvcMatchers() no longer exists in Spring Security 7; use requestMatchers(...)

**Remediation.** Use requestMatchers("/path/**") (PathPattern semantics) and re-test trailing slash and /api vs /api/** matching with a MockMvc matrix.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00022 · SB4-019 · P0 · security · `src/main/java/com/example/orders/config/ApiSecurityConfig.java:21`

```java
.and()
```

**Message.** and() no longer exists in Spring Security 7; chain configurers directly on HttpSecurity

**Remediation.** Split the chain: call each configurer on the HttpSecurity directly (http.csrf(c -> c.disable()).authorizeHttpRequests(...)); no and() in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00023 · SB4-019 · P0 · security · `src/main/java/com/example/orders/config/ApiSecurityConfig.java:23`

```java
.and()
```

**Message.** and() no longer exists in Spring Security 7; chain configurers directly on HttpSecurity

**Remediation.** Split the chain: call each configurer on the HttpSecurity directly (http.csrf(c -> c.disable()).authorizeHttpRequests(...)); no and() in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00024 · SB4-019 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:25`

```java
.and()
```

**Message.** and() no longer exists in Spring Security 7; chain configurers directly on HttpSecurity

**Remediation.** Split the chain: call each configurer on the HttpSecurity directly (http.csrf(c -> c.disable()).authorizeHttpRequests(...)); no and() in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00025 · SB4-019 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:27`

```java
.and()
```

**Message.** and() no longer exists in Spring Security 7; chain configurers directly on HttpSecurity

**Remediation.** Split the chain: call each configurer on the HttpSecurity directly (http.csrf(c -> c.disable()).authorizeHttpRequests(...)); no and() in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00026 · SB4-019 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:29`

```java
.and()
```

**Message.** and() no longer exists in Spring Security 7; chain configurers directly on HttpSecurity

**Remediation.** Split the chain: call each configurer on the HttpSecurity directly (http.csrf(c -> c.disable()).authorizeHttpRequests(...)); no and() in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00027 · SB4-019 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:31`

```java
.and()
```

**Message.** and() no longer exists in Spring Security 7; chain configurers directly on HttpSecurity

**Remediation.** Split the chain: call each configurer on the HttpSecurity directly (http.csrf(c -> c.disable()).authorizeHttpRequests(...)); no and() in 7.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00028 · SB4-020 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:7`

```java
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
```

**Message.** WebSecurityConfigurerAdapter no longer exists in Spring Security 7; migrate to SecurityFilterChain beans

**Remediation.** Declare a SecurityFilterChain @Bean (HttpSecurity parameter) and a WebSecurityCustomizer bean for web.ignoring(); rewrite configure() bodies with the lambda DSL.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 1.5 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00029 · SB4-020 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:17`

```java
public class SecurityConfig extends WebSecurityConfigurerAdapter {
```

**Message.** WebSecurityConfigurerAdapter no longer exists in Spring Security 7; migrate to SecurityFilterChain beans

**Remediation.** Declare a SecurityFilterChain @Bean (HttpSecurity parameter) and a WebSecurityCustomizer bean for web.ignoring(); rewrite configure() bodies with the lambda DSL.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 1.5 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00030 · SB4-021 · P0 · security · `src/main/java/com/example/orders/config/ApiSecurityConfig.java:22`

```java
.sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
```

**Message.** sessionManagement() (no-arg, for chaining) no longer exists in Spring Security 7; use sessionManagement(Customizer), e.g. sessionManagement(Customizer.withDefaults())

**Remediation.** Use the Customizer overload: csrf(AbstractHttpConfigurer::disable), httpBasic(Customizer.withDefaults()), formLogin(c -> c.loginPage("/login")).

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00031 · SB4-021 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:26`

```java
.formLogin().loginPage("/login").permitAll()
```

**Message.** formLogin() (no-arg, for chaining) no longer exists in Spring Security 7; use formLogin(Customizer), e.g. formLogin(Customizer.withDefaults())

**Remediation.** Use the Customizer overload: csrf(AbstractHttpConfigurer::disable), httpBasic(Customizer.withDefaults()), formLogin(c -> c.loginPage("/login")).

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00032 · SB4-021 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:28`

```java
.logout().logoutSuccessUrl("/")
```

**Message.** logout() (no-arg, for chaining) no longer exists in Spring Security 7; use logout(Customizer), e.g. logout(Customizer.withDefaults())

**Remediation.** Use the Customizer overload: csrf(AbstractHttpConfigurer::disable), httpBasic(Customizer.withDefaults()), formLogin(c -> c.loginPage("/login")).

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00033 · SB4-021 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:30`

```java
.csrf().ignoringAntMatchers("/webhooks/**")
```

**Message.** csrf() (no-arg, for chaining) no longer exists in Spring Security 7; use csrf(Customizer), e.g. csrf(Customizer.withDefaults())

**Remediation.** Use the Customizer overload: csrf(AbstractHttpConfigurer::disable), httpBasic(Customizer.withDefaults()), formLogin(c -> c.loginPage("/login")).

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.4 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00034 · SB4-022 · P0 · security · `src/main/java/com/example/orders/config/ApiSecurityConfig.java:24`

```java
.csrf(csrf -> csrf.ignoringAntMatchers("/api/webhooks/**"))
```

**Message.** ignoringAntMatchers() was removed in Spring Security 7; use csrf(c -> c.ignoringRequestMatchers(...))

**Remediation.** Define a PasswordEncoder bean (BCrypt) and use User.withDefaultPasswordEncoder() nowhere; csrf(c -> c.ignoringRequestMatchers(...)) replaces ignoringAntMatchers().

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.3 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00035 · SB4-022 · P0 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:30`

```java
.csrf().ignoringAntMatchers("/webhooks/**")
```

**Message.** ignoringAntMatchers() was removed in Spring Security 7; use csrf(c -> c.ignoringRequestMatchers(...))

**Remediation.** Define a PasswordEncoder bean (BCrypt) and use User.withDefaultPasswordEncoder() nowhere; csrf(c -> c.ignoringRequestMatchers(...)) replaces ignoringAntMatchers().

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.3 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00036 · SB4-035 · P0 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:29`

```java
mapper.enable(SerializationFeature.WRITE_ENUMS_USING_TO_STRING);
```

**Message.** SerializationFeature.WRITE_ENUMS_USING_TO_STRING was removed from SerializationFeature/DeserializationFeature; use tools.jackson.databind.cfg.EnumFeature

**Remediation.** Reference the constants on EnumFeature (JsonMapper.builder().enable(EnumFeature.WRITE_ENUMS_USING_TO_STRING)) and add enum round-trip tests.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.2 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00037 · SB4-035 · P0 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:42`

```java
builder.featuresToEnable(SerializationFeature.WRITE_ENUMS_USING_INDEX);
```

**Message.** SerializationFeature.WRITE_ENUMS_USING_INDEX was removed from SerializationFeature/DeserializationFeature; use tools.jackson.databind.cfg.EnumFeature

**Remediation.** Reference the constants on EnumFeature (JsonMapper.builder().enable(EnumFeature.WRITE_ENUMS_USING_TO_STRING)) and add enum round-trip tests.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.2 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00038 · JDK-007 · P1 · jdk · `src/main/java/com/example/orders/service/OrderService.java:15`

```java
private static final ThreadLocal<SimpleDateFormat> STAMP = ThreadLocal.withInitial(() -> new SimpleDateFormat("yyyyMMdd"));
```

**Message.** new SimpleDateFormat with the implicit default locale: since JDK 9 the default locale data is CLDR (JEP 252), so AM/PM markers, weekday and month names for the default (zh_CN) locale differ from the JDK 8 JRE data — pass Locale.ROOT for machine formats or use DateTimeFormatter.ofPattern(pattern, Locale.ROOT)

**Remediation.** For machine-readable output pass Locale.ROOT (SimpleDateFormat(pattern, Locale.ROOT), DateTimeFormatter.ofPattern(pattern, Locale.ROOT)); for zh_CN UI text pin the symbols explicitly (DateTimeFormatterBuilder.withLocale + DecimalFormatSymbols) and re-golden the expected strings, because JDK 8's JRE locale data and JDK 9+'s CLDR render AM/PM, weekday and month names differently.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/252

### F-00039 · JDK-007 · P1 · jdk · `src/main/java/com/example/orders/service/OrderService.java:17`

```java
private static final SimpleDateFormat LEGACY_DATE = new SimpleDateFormat("dd/MM/yyyy");
```

**Message.** new SimpleDateFormat with the implicit default locale: since JDK 9 the default locale data is CLDR (JEP 252), so AM/PM markers, weekday and month names for the default (zh_CN) locale differ from the JDK 8 JRE data — pass Locale.ROOT for machine formats or use DateTimeFormatter.ofPattern(pattern, Locale.ROOT)

**Remediation.** For machine-readable output pass Locale.ROOT (SimpleDateFormat(pattern, Locale.ROOT), DateTimeFormatter.ofPattern(pattern, Locale.ROOT)); for zh_CN UI text pin the symbols explicitly (DateTimeFormatterBuilder.withLocale + DecimalFormatSymbols) and re-golden the expected strings, because JDK 8's JRE locale data and JDK 9+'s CLDR render AM/PM, weekday and month names differently.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/252

### F-00040 · SB4-001 · P1 · starters · `pom.xml:27`

```java
<dependency>
```

**Message.** spring-boot-starter-web is deprecated in Boot 4; the MVC starter is now spring-boot-starter-webmvc

**Remediation.** Replace the artifactId with spring-boot-starter-webmvc (keep exclusions as they are).

**Automation.** `io.quietstack.sb4recipes.sb4-starters` · **Effort.** 0.1 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00041 · SB4-002 · P1 · starters · `pom.xml:31`

```java
<dependency>
```

**Message.** spring-boot-starter-json is deprecated in Boot 4; the Jackson starter is now spring-boot-starter-jackson

**Remediation.** Replace the artifactId with spring-boot-starter-jackson; it brings Jackson 3 (tools.jackson.*).

**Automation.** `io.quietstack.sb4recipes.sb4-starters` · **Effort.** 0.1 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00042 · SB4-005 · P1 · testing · `src/test/java/com/example/orders/OrdersApplicationTests.java:15`

```java
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
```

**Message.** JsonPath usage without an explicit com.jayway.jsonpath:json-path dependency (test scope)

**Remediation.** Add com.jayway.jsonpath:json-path with test scope (or the Boot 4 test starter that carries it); AssertJ and Hamcrest are unaffected.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.1 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00043 · SB4-005 · P1 · testing · `src/test/java/com/example/orders/OrdersApplicationTests.java:36`

```java
mvc.perform(get("/api/orders/1")).andExpect(status().isOk()).andExpect(jsonPath("$.status").exists());
```

**Message.** JsonPath usage without an explicit com.jayway.jsonpath:json-path dependency (test scope)

**Remediation.** Add com.jayway.jsonpath:json-path with test scope (or the Boot 4 test starter that carries it); AssertJ and Hamcrest are unaffected.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.1 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00044 · SB4-007 · P1 · starters · `src/main/java/com/example/orders/config/JacksonConfig.java:9`

```java
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
```

**Message.** Import of org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration moved to org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration

**Remediation.** Re-target the import to the module package (org.springframework.boot.<tech>.autoconfigure) and depend on spring-boot-<tech> instead of spring-boot-autoconfigure.

**Automation.** `org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00045 · SB4-010 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:12`

```java
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
```

**Message.** Jackson2ObjectMapperBuilder is Jackson 2-only in Spring Framework 7; use the Jackson 3 counterpart (JsonMapper / JacksonJsonHttpMessageConverter)

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00046 · SB4-010 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:13`

```java
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilderCustomizer;
```

**Message.** Jackson2ObjectMapperBuilderCustomizer is Jackson 2-only in Spring Framework 7; use the Jackson 3 counterpart (JsonMapper / JacksonJsonHttpMessageConverter)

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00047 · SB4-010 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:14`

```java
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
```

**Message.** MappingJackson2HttpMessageConverter is Jackson 2-only in Spring Framework 7; use the Jackson 3 counterpart (JsonMapper / JacksonJsonHttpMessageConverter)

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00048 · SB4-010 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:22`

```java
public class JacksonConfig implements Jackson2ObjectMapperBuilderCustomizer {
```

**Message.** Jackson2ObjectMapperBuilderCustomizer is Jackson 2-only in Spring Framework 7; use the Jackson 3 counterpart (JsonMapper / JacksonJsonHttpMessageConverter)

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00049 · SB4-010 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:25`

```java
public ObjectMapper objectMapper() {
```

**Message.** @Bean method 'objectMapper' returns a Jackson 2 ObjectMapper; Boot 4 expects a tools.jackson.databind.json.JsonMapper bean

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00050 · SB4-010 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:34`

```java
public MappingJackson2HttpMessageConverter jsonConverter(ObjectMapper mapper) {
```

**Message.** MappingJackson2HttpMessageConverter is Jackson 2-only in Spring Framework 7; use the Jackson 3 counterpart (JsonMapper / JacksonJsonHttpMessageConverter)

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00051 · SB4-010 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:36`

```java
return new MappingJackson2HttpMessageConverter(mapper);
```

**Message.** MappingJackson2HttpMessageConverter is Jackson 2-only in Spring Framework 7; use the Jackson 3 counterpart (JsonMapper / JacksonJsonHttpMessageConverter)

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00052 · SB4-010 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:40`

```java
public void customize(Jackson2ObjectMapperBuilder builder) {
```

**Message.** Jackson2ObjectMapperBuilder is Jackson 2-only in Spring Framework 7; use the Jackson 3 counterpart (JsonMapper / JacksonJsonHttpMessageConverter)

**Remediation.** Replace ObjectMapper beans with tools.jackson.databind.json.JsonMapper beans; use JacksonJsonHttpMessageConverter and JsonMapperBuilderCustomizer (Boot 4).

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.4 h · **Ref.** https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Migration-Guide

### F-00053 · SB4-011 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:27`

```java
mapper.registerModule(new JavaTimeModule());
```

**Message.** JavaTimeModule is unnecessary in Jackson 3: java.time (de)serialization lives in tools.jackson.databind

**Remediation.** Delete the registerModule(new JavaTimeModule()) call and the com.fasterxml.jackson.datatype:jackson-datatype-jsr310 dependency; register only third-party modules through JsonMapper.builder().

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00054 · SB4-011 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:41`

```java
builder.modulesToInstall(new JavaTimeModule());
```

**Message.** JavaTimeModule is unnecessary in Jackson 3: java.time (de)serialization lives in tools.jackson.databind

**Remediation.** Delete the registerModule(new JavaTimeModule()) call and the com.fasterxml.jackson.datatype:jackson-datatype-jsr310 dependency; register only third-party modules through JsonMapper.builder().

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00055 · SB4-012 · P1 · jackson · `src/main/resources/application-prod.properties:1`

```java
# Production profile, carried over from Boot 2.x.
```

**Message.** No explicit spring.jackson.mapper.sort-properties-alphabetically: Jackson 3 serializes properties alphabetically (Jackson 2 kept declaration order); verify JSON contracts or pin the order

**Remediation.** Add golden-file JSON contract tests for public DTOs, pin the order with @JsonPropertyOrder, or set spring.jackson.mapper.sort-properties-alphabetically=false during the transition.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00056 · SB4-013 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:27`

```java
mapper.registerModule(new JavaTimeModule());
```

**Message.** ObjectMapper.registerModule() no longer exists in Jackson 3 (the mapper is immutable); configure through JsonMapper.builder()

**Remediation.** Move every configuration call to JsonMapper.builder() (enable/disable/addModule/...) and build the mapper once; inject the resulting JsonMapper.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00057 · SB4-013 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:28`

```java
mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);
```

**Message.** ObjectMapper.configure() no longer exists in Jackson 3 (the mapper is immutable); configure through JsonMapper.builder()

**Remediation.** Move every configuration call to JsonMapper.builder() (enable/disable/addModule/...) and build the mapper once; inject the resulting JsonMapper.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00058 · SB4-013 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:29`

```java
mapper.enable(SerializationFeature.WRITE_ENUMS_USING_TO_STRING);
```

**Message.** ObjectMapper.enable() no longer exists in Jackson 3 (the mapper is immutable); configure through JsonMapper.builder()

**Remediation.** Move every configuration call to JsonMapper.builder() (enable/disable/addModule/...) and build the mapper once; inject the resulting JsonMapper.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00059 · SB4-013 · P1 · jackson · `src/main/java/com/example/orders/config/JacksonConfig.java:35`

```java
mapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
```

**Message.** ObjectMapper.setSerializationInclusion() no longer exists in Jackson 3 (the mapper is immutable); configure through JsonMapper.builder()

**Remediation.** Move every configuration call to JsonMapper.builder() (enable/disable/addModule/...) and build the mapper once; inject the resulting JsonMapper.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00060 · SB4-014 · P1 · jackson · `src/main/java/com/example/orders/service/InventoryClient.java:19`

```java
} catch (JsonProcessingException e) {
```

**Message.** JsonProcessingException is a checked Jackson 2 exception; Jackson 3 throws unchecked tools.jackson.core.JacksonException

**Remediation.** Remove throws clauses and catch blocks for the checked exceptions (or catch tools.jackson.core.JacksonException); re-read methods that relied on the checked exception for control flow.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00061 · SB4-014 · P1 · jackson · `src/main/java/com/example/orders/service/InventoryClient.java:24`

```java
private JsonNode parse(String body) throws JsonProcessingException {
```

**Message.** JsonProcessingException is a checked Jackson 2 exception; Jackson 3 throws unchecked tools.jackson.core.JacksonException

**Remediation.** Remove throws clauses and catch blocks for the checked exceptions (or catch tools.jackson.core.JacksonException); re-read methods that relied on the checked exception for control flow.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00062 · SB4-014 · P1 · jackson · `src/main/java/com/example/orders/web/OrderController.java:21`

```java
public String order(@PathVariable Long id) throws JsonProcessingException {
```

**Message.** JsonProcessingException is a checked Jackson 2 exception; Jackson 3 throws unchecked tools.jackson.core.JacksonException

**Remediation.** Remove throws clauses and catch blocks for the checked exceptions (or catch tools.jackson.core.JacksonException); re-read methods that relied on the checked exception for control flow.

**Automation.** `io.quietstack.sb4recipes.sb4-jackson-3` · **Effort.** 0.3 h · **Ref.** https://github.com/FasterXML/jackson/wiki/Jackson-3-Release-Notes

### F-00063 · SB4-023 · P1 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:10`

```java
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
```

**Message.** AntPathRequestMatcher is deprecated in Spring Security 7; migrate to PathPatternRequestMatcher

**Remediation.** Use PathPatternRequestMatcher.withDefaults().matcher("/path/**") (or requestMatchers in the DSL); constructor shapes differ so this is a manual edit.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.3 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00064 · SB4-023 · P1 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:41`

```java
public AntPathRequestMatcher apiMatcher() {
```

**Message.** AntPathRequestMatcher is deprecated in Spring Security 7; migrate to PathPatternRequestMatcher

**Remediation.** Use PathPatternRequestMatcher.withDefaults().matcher("/path/**") (or requestMatchers in the DSL); constructor shapes differ so this is a manual edit.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.3 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00065 · SB4-023 · P1 · security · `src/main/java/com/example/orders/config/SecurityConfig.java:42`

```java
return new AntPathRequestMatcher("/api/**");
```

**Message.** AntPathRequestMatcher is deprecated in Spring Security 7; migrate to PathPatternRequestMatcher

**Remediation.** Use PathPatternRequestMatcher.withDefaults().matcher("/path/**") (or requestMatchers in the DSL); constructor shapes differ so this is a manual edit.

**Automation.** `io.quietstack.sb4recipes.sb4-security-7` · **Effort.** 0.3 h · **Ref.** https://docs.spring.io/spring-security/reference/migration/index.html

### F-00066 · SB4-025 · P1 · persistence · `src/main/java/com/example/orders/repository/OrderEntity.java:17`

```java
@Type(type = "json")
```

**Message.** @Type(type = was removed in Hibernate ORM 7

**Remediation.** Use JPA 3.2 / Hibernate 6+ APIs: TupleTransformer + ResultListTransformer, @JdbcTypeCode(SqlTypes.JSON) for JSON columns, @Type(MyType.class) with a typed class, and remove explicit dialects.

**Automation.** `io.quietstack.sb4recipes.sb4-hibernate-7` · **Effort.** 0.8 h · **Ref.** https://hibernate.org/orm/documentation/

### F-00067 · SB4-025 · P1 · persistence · `src/main/java/com/example/orders/repository/ReportRepository.java:15`

```java
entityManager.unwrap(Session.class).doWork(connection -> connection.createStatement().execute("vacuum orders"));
```

**Message.** .doWork( was removed in Hibernate 7; use Session.doReturningWork/jdbc work via Hibernate 6+ alternatives or JdbcTemplate

**Remediation.** Use JPA 3.2 / Hibernate 6+ APIs: TupleTransformer + ResultListTransformer, @JdbcTypeCode(SqlTypes.JSON) for JSON columns, @Type(MyType.class) with a typed class, and remove explicit dialects.

**Automation.** `io.quietstack.sb4recipes.sb4-hibernate-7` · **Effort.** 0.8 h · **Ref.** https://hibernate.org/orm/documentation/

### F-00068 · SB4-027 · P1 · properties · `src/main/resources/application-prod.properties:2`

```java
spring.mvc.pathmatch.matching-strategy=ant_path_matcher
```

**Message.** Property spring.mvc.pathmatch.matching-strategy was removed in Boot 4 (no replacement)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00069 · SB4-027 · P1 · properties · `src/main/resources/application-prod.properties:3`

```java
spring.mvc.converters.preferred-json-mapper=gson
```

**Message.** Property spring.mvc.converters.preferred-json-mapper was removed in Boot 4 (no replacement)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00070 · SB4-027 · P1 · properties · `src/main/resources/application.yml:26`

```java
max-age: 3600
```

**Message.** Property spring.resources.cache.cachecontrol.max-age moved to spring.web.resources.cache.cachecontrol.max-age in Boot 4 (silently ignored at the old key)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00071 · SB4-027 · P1 · properties · `src/main/resources/application.yml:28`

```java
static-path-pattern: /static/**
```

**Message.** Property spring.mvc.static-path-pattern moved to spring.web.resources.static-path-pattern in Boot 4 (silently ignored at the old key)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00072 · SB4-027 · P1 · properties · `src/main/resources/application.yml:29`

```java
locale: de_DE
```

**Message.** Property spring.mvc.locale moved to spring.web.locale in Boot 4 (silently ignored at the old key)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00073 · SB4-027 · P1 · properties · `src/main/resources/application.yml:30`

```java
locale-resolver: fixed
```

**Message.** Property spring.mvc.locale-resolver moved to spring.web.locale-resolver in Boot 4 (silently ignored at the old key)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00074 · SB4-027 · P1 · properties · `src/main/resources/application.yml:37`

```java
max-http-header-size: 32KB
```

**Message.** Property server.max-http-header-size moved to server.max-http-request-header-size in Boot 4 (silently ignored at the old key)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00075 · SB4-027 · P1 · properties · `src/main/resources/application.yml:39`

```java
max-http-form-post-size: 4MB
```

**Message.** Property server.tomcat.max-http-form-post-size was removed in Boot 4 (no replacement)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00076 · SB4-028 · P1 · virtual-threads · `src/main/resources/application.yml:6`

```java
enabled: true
```

**Message.** Virtual threads enabled but no spring.datasource.hikari.maximum-pool-size: HikariCP defaults to 10 connections, so unbounded virtual threads queue on the pool and hit connection-timeout under load

**Remediation.** Size the pool deliberately: spring.datasource.hikari.maximum-pool-size to the database capacity, tune connection-timeout, and bulkhead database-bound work (spring.task.execution.simple.concurrency-limit or a Semaphore). JDK 24+ removed carrier pinning, so the pool is now the first bottleneck.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/491

### F-00077 · SB4-029 · P1 · virtual-threads · `src/main/java/com/example/orders/service/OrderService.java:31`

```java
public synchronized String load(long id) {
```

**Message.** synchronized method contains blocking call(s) getConnection()@32, prepareStatement()@33, executeQuery()@35: JDK 21–23 pin the carrier thread here; on JDK 24+ (JEP 491) the monitor still serializes virtual threads — prefer ReentrantLock or shrink the critical section

**Remediation.** Replace the monitor with ReentrantLock/tryLock or shrink the critical section to the in-memory part. On JDK 24+ (JEP 491) synchronized no longer pins, but the lock still serializes virtual threads; run tests with -Djdk.tracePinnedThreads=full on JDK 21–23.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/491

### F-00078 · SB4-029 · P1 · virtual-threads · `src/main/java/com/example/orders/service/OrderService.java:44`

```java
synchronized (this) {
```

**Message.** synchronized block contains blocking call(s) sleep()@46: JDK 21–23 pin the carrier thread here; on JDK 24+ (JEP 491) the monitor still serializes virtual threads — prefer ReentrantLock or shrink the critical section

**Remediation.** Replace the monitor with ReentrantLock/tryLock or shrink the critical section to the in-memory part. On JDK 24+ (JEP 491) synchronized no longer pins, but the lock still serializes virtual threads; run tests with -Djdk.tracePinnedThreads=full on JDK 21–23.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/491

### F-00079 · SB4-029 · P1 · virtual-threads · `src/main/resources/application.yml:14`

```java
allow-pool-suspension: true
```

**Message.** allow-pool-suspension=true: with HikariCP < 5 the synchronized borrow path pinned carriers on JDK 21–23; Boot 4 ships HikariCP 6 (ReentrantLock), so drop the flag unless you measured a gain

**Remediation.** Replace the monitor with ReentrantLock/tryLock or shrink the critical section to the in-memory part. On JDK 24+ (JEP 491) synchronized no longer pins, but the lock still serializes virtual threads; run tests with -Djdk.tracePinnedThreads=full on JDK 21–23.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/491

### F-00080 · SB4-030 · P1 · virtual-threads · `src/main/java/com/example/orders/service/OrderService.java:16`

```java
private static final InheritableThreadLocal<String> TENANT = new InheritableThreadLocal<>();
```

**Message.** ThreadLocal 'TENANT' is written but never removed: every virtual thread materialises its own copy (memory amplification) and pooled executors inherit stale values — remove it in finally or use ScopedValue

**Remediation.** Remove ThreadLocal state in finally blocks (or use ScopedValue on Java 25, JEP 506), propagate MDC with a TaskDecorator/ContextSnapshot, replace static SimpleDateFormats with DateTimeFormatter, and avoid MODE_INHERITABLETHREADLOCAL with pooled executors.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/506

### F-00081 · SB4-030 · P1 · virtual-threads · `src/main/java/com/example/orders/service/OrderService.java:17`

```java
private static final SimpleDateFormat LEGACY_DATE = new SimpleDateFormat("dd/MM/yyyy");
```

**Message.** Shared static SimpleDateFormat/DecimalFormat is not thread-safe; with virtual threads the per-thread-instance fix becomes a memory cost — use DateTimeFormatter (immutable)

**Remediation.** Remove ThreadLocal state in finally blocks (or use ScopedValue on Java 25, JEP 506), propagate MDC with a TaskDecorator/ContextSnapshot, replace static SimpleDateFormats with DateTimeFormatter, and avoid MODE_INHERITABLETHREADLOCAL with pooled executors.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/506

### F-00082 · SB4-030 · P1 · virtual-threads · `src/main/java/com/example/orders/service/OrderService.java:27`

```java
MDC.put("orderId", String.valueOf(id));
```

**Message.** MDC.put without MDC.clear/remove or a TaskDecorator: trace ids leak or vanish across virtual and pooled threads — clean up in finally or propagate with a decorator

**Remediation.** Remove ThreadLocal state in finally blocks (or use ScopedValue on Java 25, JEP 506), propagate MDC with a TaskDecorator/ContextSnapshot, replace static SimpleDateFormats with DateTimeFormatter, and avoid MODE_INHERITABLETHREADLOCAL with pooled executors.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/506

### F-00083 · SB4-034 · P1 · starters · `pom.xml:52`

```java
<dependency>
```

**Message.** spring-boot-autoconfigure is no longer a monolithic jar in Boot 4; declare the specific spring-boot-<tech> module

**Remediation.** Depend on the specific spring-boot-<tech> module(s) you use (spring-boot-jackson, spring-boot-jdbc, ...) instead of spring-boot-autoconfigure.

**Automation.** `org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0` · **Effort.** 0.3 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00084 · SB4-036 · P1 · persistence · `src/main/java/com/example/orders/service/InventoryClient.java:17`

```java
String body = restTemplate.getForObject("https://inventory.example.com/stock/{sku}", String.class, sku);
```

**Message.** @Transactional method 'stock' calls restTemplate.getForObject() (RestTemplate) inside the transaction: the JDBC connection, row locks and pending writes stay open across the network round trip (connection-pool exhaustion, transaction timeout, rollback/write skew after the remote side already acted) — move the remote call outside the transaction boundary or run it after commit

**Remediation.** Move the remote call outside the transaction boundary: perform the HTTP/Feign/messaging call before opening the transaction or after commit (e.g. @TransactionalEventListener(phase = AFTER_COMMIT)), keep only database work inside @Transactional, and configure a transaction timeout. Holding a JDBC connection and row locks across network I/O causes pool exhaustion, long-held locks and rollback/write skew after the remote side has acted.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html

### F-00085 · JDK-018 · P2 · jdk · `src/main/java/com/example/orders/service/OrderService.java:17`

```java
private static final SimpleDateFormat LEGACY_DATE = new SimpleDateFormat("dd/MM/yyyy");
```

**Message.** static SimpleDateFormat is shared by every thread; the class is not synchronized, so concurrent format() calls corrupt the output — DateTimeFormatter is immutable, or keep a ThreadLocal<SimpleDateFormat>

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00086 · JDK-018 · P2 · jdk · `src/main/java/com/example/orders/service/OrderService.java:28`

```java
return load(id) + " " + STAMP.get().format(new java.util.Date()) + " " + LEGACY_DATE.format(new java.util.Date());
```

**Message.** java.util.Date is mutable and bound to the default time zone: its accessors and toString() depend on the platform zone, and JDK 9+ ships newer tzdb/CLDR data than JDK 8 — use Instant (machine timestamps) or LocalDateTime/ZonedDateTime (java.time)

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00087 · SB4-006 · P2 · starters · `src/main/java/com/example/orders/actuator/OrdersHealthIndicator.java:3`

```java
import org.springframework.boot.actuate.health.Health;
```

**Message.** Import of org.springframework.boot.actuate.health.Health moved to org.springframework.boot.health.contributor.Health

**Remediation.** Re-target the import to the Boot 4 package and add the matching module (spring-boot-health, spring-boot-micrometer); UpgradeSpringBoot_4_0 does most of it.

**Automation.** `org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00088 · SB4-006 · P2 · starters · `src/main/java/com/example/orders/actuator/OrdersHealthIndicator.java:4`

```java
import org.springframework.boot.actuate.health.HealthIndicator;
```

**Message.** Import of org.springframework.boot.actuate.health.HealthIndicator moved to org.springframework.boot.health.contributor.HealthIndicator

**Remediation.** Re-target the import to the Boot 4 package and add the matching module (spring-boot-health, spring-boot-micrometer); UpgradeSpringBoot_4_0 does most of it.

**Automation.** `org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00089 · SB4-026 · P2 · persistence · `src/main/resources/application-prod.properties:4`

```java
spring.jpa.properties.hibernate.transaction.jta_platform=org.hibernate.engine.transaction.jts.platform.internal.JBossAppServerJtaPlatform
```

**Message.** Property spring.jpa.properties.hibernate.transaction.jta_platform=org.hibernate.engine.transaction.jts.platform.internal.JBossAppServerJtaPlatform has no effect with Hibernate 7; remove it

**Remediation.** Delete the property: Hibernate 7 detects the dialect itself and the generator-mapping/JTA keys are ignored.

**Automation.** `io.quietstack.sb4recipes.sb4-hibernate-7` · **Effort.** 0.1 h · **Ref.** https://hibernate.org/orm/documentation/

### F-00090 · SB4-026 · P2 · persistence · `src/main/resources/application.yml:20`

```java
dialect: org.hibernate.dialect.PostgreSQLDialect
```

**Message.** Property spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect has no effect with Hibernate 7; remove it

**Remediation.** Delete the property: Hibernate 7 detects the dialect itself and the generator-mapping/JTA keys are ignored.

**Automation.** `io.quietstack.sb4recipes.sb4-hibernate-7` · **Effort.** 0.1 h · **Ref.** https://hibernate.org/orm/documentation/

### F-00091 · SB4-026 · P2 · persistence · `src/main/resources/application.yml:22`

```java
new_generator_mappings: false
```

**Message.** Property spring.jpa.properties.hibernate.id.new_generator_mappings=false has no effect with Hibernate 7; remove it

**Remediation.** Delete the property: Hibernate 7 detects the dialect itself and the generator-mapping/JTA keys are ignored.

**Automation.** `io.quietstack.sb4recipes.sb4-hibernate-7` · **Effort.** 0.1 h · **Ref.** https://hibernate.org/orm/documentation/

### F-00092 · SB4-031 · P2 · virtual-threads · `src/main/java/com/example/orders/service/NotificationService.java:11`

```java
private final ExecutorService pool = Executors.newFixedThreadPool(8);
```

**Message.** Platform-thread executor (Executors.newFixedThreadPool(): I/O-bound tasks here bypass virtual threads and cap concurrency at the pool size

**Remediation.** For I/O-bound tasks use Executors.newVirtualThreadPerTaskExecutor() or set spring.task.execution.simple.concurrency-limit; keep platform pools only for CPU-bound work and document why.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://docs.spring.io/spring-boot/how-to/concurrency.html

### F-00093 · SB4-031 · P2 · virtual-threads · `src/main/resources/application.yml:34`

```java
size: 16
```

**Message.** spring.task.execution.pool.size is ignored when virtual threads are enabled; use spring.task.execution.simple.concurrency-limit (or ...scheduling.simple.concurrency-limit) to bound concurrency

**Remediation.** For I/O-bound tasks use Executors.newVirtualThreadPerTaskExecutor() or set spring.task.execution.simple.concurrency-limit; keep platform pools only for CPU-bound work and document why.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://docs.spring.io/spring-boot/how-to/concurrency.html

### F-00094 · SB4-037 · P2 · persistence · `src/main/resources/application.yml:1`

```java
spring:
```

**Message.** No explicit spring.jpa.open-in-view=false: Spring Boot defaults to true and keeps the EntityManager and JDBC connection open through view rendering/serialization — set spring.jpa.open-in-view=false in application.yml or application.properties

**Remediation.** Set spring.jpa.open-in-view=false in application.yml/application.properties (open-in-view is a warning-level performance and connection-lifetime risk, not a compile error) and fetch lazy associations inside the service transaction with fetch joins or DTO projections.

**Automation.** manual · **Effort.** 0.1 h · **Ref.** https://docs.spring.io/spring-boot/how-to/data-access.html#howto.data-access.open-in-view

