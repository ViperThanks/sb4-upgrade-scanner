# sb4-upgrade-scanner

**Static readiness scanner for the whole JDK 8/11/17 → 21/25 + Spring Boot 3 → 4 migration funnel.** Point it at a
repository and get every place the jump breaks: starter renames, Jackson 3 package and API moves, the `@MockBean`
removal, Spring Security 7's gone DSL, Hibernate 7 API removals, moved configuration keys, the Java 25 virtual-thread
traps that only show up in production (HikariCP pool exhaustion, ThreadLocal footprint, platform-thread pools kept for
I/O) — **and** the JDK runtime traps that compile green and blow up on the first start: removed JVM flags in the
Dockerfile and launch scripts, `spring.factories` auto-configurations that Boot 3 silently drops, removed Java EE and
`sun.misc` APIs, `Unsafe`, CLDR and UTF-8 default shifts, legacy bytecode libraries and toolchain pins.
Deterministic, local, zero upload — nothing leaves your machine.

It catches what a recipe-driven migration misses: **runtime defaults, Security 7 chain structure, virtual-thread
behaviour, dependency landmines, JVM launch flags** — and pairs every finding with a remediation, an effort estimate
and the OpenRewrite recipe (if any) that automates the mechanical part.

- 55 deterministic rules — 35 Spring Boot 4 rules (`SB4-001..035`) and 20 JDK 8 → 21/25 rules (`JDK-001..020`) — each
  with a positive and a negative test
- Scans Java, `pom.xml`, YAML/properties, `META-INF/spring.factories`, `Dockerfile`/`Dockerfile.*`/`*.dockerfile`,
  `*.sh`, `jvm.options`, `Procfile` and the `JAVA_OPTS`/`JAVA_TOOL_OPTIONS` of Kubernetes manifests
- `--profile all|sb4|jdk8-to-25`: the full funnel, or a focused JDK-upgrade readiness pass
- Outputs `findings.json` (sorted, stable schema), `executive-summary.md` (P0 blockers, person-days, waves) and a
  self-contained `report.html` (no CDN, opens offline)
- Zero runtime dependencies in `sb4-core` — designed to be embedded verbatim in a JetBrains IntelliJ Platform plugin
- Ships 9 Apache-2.0 OpenRewrite YAML recipes for the mechanical fixes
- Runs on JDK 21–25 (compiled with `--release 21`)

## Quick start

Requirements: JDK 21 or newer and Maven 3.9+ (a Maven wrapper is on the roadmap). No network access is needed
at scan time.

```bash
git clone <your-handle>/sb4-upgrade-scanner && cd sb4-upgrade-scanner
mvn -B -q -DskipTests package
java -jar sb4-cli/target/sb4-cli-0.2.0-shaded.jar scan path/to/your-app --out sb4-report
java -jar sb4-cli/target/sb4-cli-0.2.0-shaded.jar scan path/to/jdk8-app --profile jdk8-to-25 --out jdk-report
```

```
sb4scan 0.2.0: 92 findings (P0=37 P1=46 P2=9) in samples/boot32-vulnerable [profile=all] · 14.6 person-days (range 13.1–16.8) · rules=55
  wrote sb4-report/findings.json
  wrote sb4-report/executive-summary.md
  wrote sb4-report/report.html
  wrote sb4-report/findings.md
  top rules:
    P0 SB4-003 starter-undertow-removed ×1
    P0 SB4-008 jackson2-imports ×7
    ...
```

### Commands

| Command | What it does |
|---|---|
| `scan <dir> [--out DIR] [--format json,md,html] [--profile all\|sb4\|jdk8-to-25] [--fail-on P0\|P1\|P2] [--quiet]` | Scan a Maven or Gradle layout project and write the reports. `--profile` picks the rule family (`all` by default). Exit code `2` when `--fail-on` is met (CI gate), `1` on error. |
| `rules [--format table\|md\|json] [--profile ...]` | The rule catalog (id, category, default severity, effort per finding), optionally narrowed to one family. |
| `facts` | The version-sensitive facts table behind the rules (moved properties, package moves, `javax.*` remnants, JVM flags removed before JDK 21 and their behaviour on JDK 25) with its `Verified on` date. |
| `recipes [export --dir DIR]` | List or export the shipped OpenRewrite YAML recipes. |
| `sb4scan --version` / `--help` | picocli help; subcommands accept `-h` too. |

### Profiles

| Profile | Rules | Use it for |
|---|---|---|
| `all` (default) | `SB4-*` + `JDK-*` (55) | The full funnel: a Boot 2.7/JDK 8 service that has to reach Boot 4 on JDK 21/25. |
| `sb4` | `SB4-*` (35) | A service already on JDK 17/21 that only needs the Boot 3 → 4 step. |
| `jdk8-to-25` | `JDK-*` (20) | The JDK upgrade alone, before any Boot upgrade: launch files, removed APIs, defaults, toolchain. |

The two families partition the catalog exactly (`sb4` + `jdk8-to-25` findings = `all` findings), so a focused pass
never hides a blocker from the other family and the JSON carries the profile it was produced with.

### Severity model

| Severity | Meaning |
|---|---|
| **P0** | Upgrade fails to compile or the application context cannot start (removed API, missing starter, `@MockBean`, a JVM flag the JVM rejects, a `spring.factories` key Boot 3 never reads). |
| **P1** | Compiles, but runtime behaviour changes (JSON contracts, authorization matching, ThreadLocal bleed, silently ignored properties, pool exhaustion, locale/charset defaults, ZGC mode drift). |
| **P2** | Maintenance risk or deprecated-but-working API. |

Findings are sorted P0 → P1 → P2, then rule id, file and line, and numbered `F-00001…`, so two scans of the same
commit produce byte-identical output (apart from the `generatedAt` timestamp). Rules narrow severity from
project facts: Jackson 2 findings drop to P1 when `jackson-databind` 2.x is declared explicitly, virtual-thread
rules upgrade from P2 to P1 when `spring.threads.virtual.enabled=true`, a GC logging flag the JVM still accepts with
a warning (`-XX:+PrintGCDetails`) drops to P1 while the removed cgroup flag that aborts startup rises to P0, and a
JDK 8 base image becomes P0 when the build already targets release 21 (`UnsupportedClassVersionError`).

### Sample output (executive summary)

```markdown
## Verdict

**NO-GO** until all 47 P0 blockers are closed.

## Severity counts

| Severity | Count | Meaning |
|---|---|---|
| P0 | 47 | Compile failure or context cannot start |
| P1 | 59 | Compiles, but runtime behaviour changes |
| P2 | 11 | Maintenance risk or deprecated API |

## Remediation waves

| Wave | Goal | Exit criteria | Est. days |
|---|---|---|---|
| W1 Boot 3.5 latest + JDK 21 baseline | Last 3.x step | Parent at 3.5.x; `spring-boot-properties-migrator` reports zero deprecated keys (SB4-026/027); release 21, removed JVM flags/APIs gone, `spring.factories` migrated (JDK-001..020) | … |
| W2 Boot 4.0 → 4.x + Jackson 3 | Compile + context start | Starters renamed (SB4-001..004), Jackson 3 imports/APIs done, `@MockitoBean` everywhere | … |
| W3 Spring Security 7 | Authorization parity | Lambda DSL only (SB4-017..023); MockMvc authz matrix green per chain | … |
```

The full reports for both fixtures are committed and re-verified on every build:

- `samples/boot32-vulnerable` → `samples/expected-output/` — a Boot 3.2 service (92 findings; the JDK rules add the
  CLDR `SimpleDateFormat` and shared-`Date` findings on top of the 88 Boot 4 findings).
- `samples/jdk8-legacy-service` → `samples/expected-jdk8-output/` — a JDK 8 + Boot 2.7 billing service with CMS/PermGen
  flags in `start.sh`, `Dockerfile`, `Procfile` and the Kubernetes manifest, a `spring.factories` auto-configuration,
  JAXB/SOAP/`BASE64Encoder` imports, `Unsafe`, Nashorn, `SecurityManager`, fastjson 1.x, Lombok 1.18.20 and a JDK 8
  base image (117 findings; `--profile jdk8-to-25` yields 103, `--profile sb4` 14). Every `JDK-*` rule fires at least once.

## Rule catalog (55 rules)

Each finding carries `ruleId`, `severity`, `category`, `file`, `line`, `snippet`, `message`, `remediation`,
`estimatedHours` and the automating `recipe` (or `manual`). `h/finding` is the unit effort the estimator uses.
Rules are sorted by id; the `jdk` category maps to wave W1 (the Boot 3.5 pre-flight that also establishes the JDK 17/21
baseline). Every JDK rule cites the JEP or JDK document behind the change, and the JVM flag behaviour was verified by
starting `java -XX:<flag> -version` on OpenJDK 25.

| ID | Rule | Category | Default | h/finding | Detects | Automation |
|---|---|---|---|---|---|---|
| JDK-001 | `spring-factories-autoconfiguration` | jdk | P0 | 0.5 | META-INF/spring.factories still registers auto-configurations under EnableAutoConfiguration (silently dropped since Boot 3) | `UpgradeSpringBoot_3_0` |
| JDK-002 | `jvm-flags-removed` | jdk | P0 | 0.2 | JVM flags removed before JDK 21 in Dockerfiles, launch scripts and manifests (CMS, PermGen, legacy GC logging) | manual |
| JDK-003 | `jdk8-ee-internal-packages` | jdk | P0 | 0.4 | Java EE packages and JDK 8 internals removed from the JDK (javax.xml.bind, javax.xml.ws, javax.activation, CORBA, sun.misc.BASE64*, com.sun.image.codec) | `JakartaEE10` |
| JDK-004 | `security-manager-thread-stop` | jdk | P0 | 0.5 | SecurityManager / AccessController (JEP 411, disabled by JEP 486) and Thread.stop()/suspend()/resume() | manual |
| JDK-005 | `sun-misc-unsafe` | jdk | P0 | 1.0 | Direct sun.misc.Unsafe memory and field access (JEP 471 deprecation, JEP 498 terminal warnings in JDK 24) | manual |
| JDK-006 | `reflection-jdk-internals` | jdk | P1 | 0.5 | setAccessible(true) without --add-opens (InaccessibleObjectException since JDK 17, JEP 403) or Class.forName on sun.*/com.sun.* classes | manual |
| JDK-007 | `cldr-locale-shift` | jdk | P1 | 0.3 | SimpleDateFormat / DateFormat.get*Instance with the implicit default or a zh_CN locale (CLDR is the default locale data since JDK 9, JEP 252) | manual |
| JDK-008 | `default-charset-utf8` | jdk | P1 | 0.2 | Charset-dependent I/O without an explicit charset (JEP 400: the default charset is UTF-8 since JDK 18, the platform encoding before) | manual |
| JDK-009 | `legacy-bytecode-libraries` | jdk | P0 | 0.5 | Bytecode/reflection libraries incompatible with JDK 21/25 (Lombok < 1.18.30, fastjson 1.x, cglib, ASM < 9.5, Groovy < 4, Javassist < 3.29, Kryo < 5.4, Byte Buddy < 1.14.9) | `UpgradeDependencyVersion` |
| JDK-010 | `finalize-override` | jdk | P1 | 0.5 | finalize() override (deprecated for removal by JEP 421 in JDK 18) | manual |
| JDK-011 | `boxed-constructor` | jdk | P1 | 0.05 | new Integer/Long/Double/Boolean/... constructors (terminally deprecated since JDK 16, JEP 390) | `Java8toJava21` |
| JDK-012 | `javax-annotation-remnants` | jdk | P0 | 0.2 | javax.annotation.PostConstruct/PreDestroy/Resource/Generated/Nullable (left the JDK in 11; Boot 3+ only processes jakarta.annotation, JSR-305 has no successor) | `JakartaEE10` |
| JDK-013 | `jvm-container-memory` | jdk | P1 | 0.3 | Container JVM memory misconfiguration: removed -XX:+UseCGroupMemoryLimitForHeap, or a hardcoded -Xmx with no -XX:MaxRAMPercentage | manual |
| JDK-014 | `url-constructor-deprecated` | jdk | P1 | 0.1 | new URL(String) constructors are deprecated since JDK 20 (checked MalformedURLException, DNS in equals/hashCode) | manual |
| JDK-015 | `nashorn-removed` | jdk | P1 | 1.0 | Nashorn usage: jdk.nashorn.* imports or ScriptEngineManager.getEngineByName("nashorn"/"javascript") (removed in JDK 15, JEP 372) | manual |
| JDK-016 | `jdk-internal-api-usage` | jdk | P1 | 0.5 | javax.xml.soap, sun.reflect.Reflection, sun.nio.ch.DirectBuffer and com.sun.xml.internal usage (removed from the JDK or strongly encapsulated) | `JakartaEE10` |
| JDK-017 | `jvm-zgc-generational` | jdk | P1 | 0.1 | ZGC mode not pinned: -XX:+UseZGC without -XX:+ZGenerational (JDK 21 runs non-generational), or -XX:-ZGenerational (ignored since JDK 24) | manual |
| JDK-018 | `legacy-date-formatting` | jdk | P2 | 0.3 | java.util.Date and shared SimpleDateFormat fields (mutable, not thread-safe, default time zone; tzdb/CLDR data differ from JDK 8) | manual |
| JDK-019 | `pinned-toolchain` | jdk | P1 | 0.3 | Maven compiler pinned to source/target 1.8 (or release < 17), maven-compiler-plugin < 3.11, maven-surefire-plugin < 3.0, or a base image below JDK 21 | `UpgradeToJava21` |
| JDK-020 | `exit-exec-finalizers` | jdk | P1 | 0.3 | System.exit in service code, Runtime.exec(String) (deprecated since JDK 18) and the removed runFinalizersOnExit / deprecated runFinalization | manual |
| SB4-001 | `starter-web-mvc` | starters | P1 | 0.1 | spring-boot-starter-web is renamed to spring-boot-starter-webmvc in Boot 4 | `sb4-starters` |
| SB4-002 | `starter-json-jackson` | starters | P1 | 0.1 | spring-boot-starter-json is renamed to spring-boot-starter-jackson (Jackson 3) in Boot 4 | `sb4-starters` |
| SB4-003 | `starter-undertow-removed` | starters | P0 | 0.3 | spring-boot-starter-undertow was removed: Boot 4 does not support Undertow | `sb4-starters` |
| SB4-004 | `starter-hateoas-removed` | starters | P0 | 0.3 | spring-boot-starter-hateoas was removed in Boot 4 (Spring HATEOAS is no longer a starter) | `sb4-starters` |
| SB4-005 | `test-jsonpath-dependency` | testing | P1 | 0.1 | JsonPath is used in tests but not declared; spring-boot-starter-test no longer brings com.jayway.jsonpath transitively | `sb4-mockito-bean` |
| SB4-006 | `actuator-package-split` | starters | P2 | 0.05 | Actuator health and metrics types moved to org.springframework.boot.health / org.springframework.boot.micrometer | `UpgradeSpringBoot_4_0` |
| SB4-007 | `autoconfigure-split-imports` | starters | P1 | 0.05 | Auto-configuration classes moved from spring-boot-autoconfigure into per-technology modules | `UpgradeSpringBoot_4_0` |
| SB4-008 | `jackson2-imports` | jackson | P0 | 0.05 | Jackson 2 imports (com.fasterxml.jackson.databind/core/datatype) do not exist in Jackson 3 | `sb4-jackson-3` |
| SB4-009 | `jackson2-object-mapper-construction` | jackson | P0 | 0.3 | new ObjectMapper() is not available in Jackson 3 (ObjectMapper is immutable; build a JsonMapper) | `sb4-jackson-3` |
| SB4-010 | `jackson2-spring-types` | jackson | P1 | 0.4 | Spring's Jackson 2 integration types are deprecated in Framework 7; expose a JsonMapper instead | `sb4-jackson-3` |
| SB4-011 | `jackson2-javatime-module` | jackson | P1 | 0.3 | Explicit JavaTimeModule registration is gone in Jackson 3 (java.time support is built-in) | `sb4-jackson-3` |
| SB4-012 | `jackson3-property-ordering` | jackson | P1 | 0.5 | Jackson 3 sorts serialized properties alphabetically by default (Jackson 2 kept declaration order) | manual |
| SB4-013 | `jackson3-mutable-mapper` | jackson | P1 | 0.3 | ObjectMapper is immutable in Jackson 3: configure(), registerModule(), enable(), ... moved to the builder | `sb4-jackson-3` |
| SB4-014 | `jackson2-checked-exception` | jackson | P1 | 0.3 | JsonProcessingException / JsonMappingException are gone: Jackson 3 throws unchecked JacksonException | `sb4-jackson-3` |
| SB4-015 | `mock-bean-removed` | testing | P0 | 0.05 | @MockBean was removed in Spring Boot 4; use @MockitoBean | `sb4-mockito-bean` |
| SB4-016 | `spy-bean-removed` | testing | P0 | 0.05 | @SpyBean was removed in Spring Boot 4; use @MockitoSpyBean | `sb4-mockito-bean` |
| SB4-017 | `security-authorize-requests` | security | P0 | 0.4 | authorizeRequests() was removed in Spring Security 7 | `sb4-security-7` |
| SB4-018 | `security-ant-matchers` | security | P0 | 0.4 | antMatchers()/mvcMatchers()/regexMatchers() were removed in Spring Security 7 | `sb4-security-7` |
| SB4-019 | `security-and-chaining` | security | P0 | 0.4 | and() chaining was removed in Spring Security 7 | `sb4-security-7` |
| SB4-020 | `security-configurer-adapter` | security | P0 | 1.5 | WebSecurityConfigurerAdapter was removed in Spring Security 7 | `sb4-security-7` |
| SB4-021 | `security-noarg-configurer-chaining` | security | P0 | 0.4 | No-arg configurer methods (csrf(), formLogin(), httpBasic(), ...) were removed in Spring Security 7 | `sb4-security-7` |
| SB4-022 | `security-removed-api` | security | P0 | 0.3 | User.withDefaultPasswordEncoder(), ignoringAntMatchers() and other 6.x deprecations were removed in Security 7 | `sb4-security-7` |
| SB4-023 | `security-deprecated-matcher` | security | P1 | 0.3 | AntPathRequestMatcher / MvcRequestMatcher are deprecated in Spring Security 7 | `sb4-security-7` |
| SB4-024 | `javax-remnants` | jakarta | P1 | 0.1 | Java EE javax.* imports have no place on the Jakarta EE 11 classpath | `JakartaEE10` |
| SB4-025 | `hibernate7-removed-api` | persistence | P1 | 0.8 | Hibernate ORM 7 removed Session.doWork(), ResultTransformer, org.hibernate.Criteria, @Type("...") and versioned dialects | `sb4-hibernate-7` |
| SB4-026 | `jpa-deprecated-properties` | persistence | P2 | 0.1 | Hibernate/JPA properties that no longer exist or no longer have an effect | `sb4-hibernate-7` |
| SB4-027 | `boot4-moved-properties` | properties | P1 | 0.05 | Spring Boot 4 moved or removed this configuration key | `sb4-properties` |
| SB4-028 | `vt-hikari-pool-size` | virtual-threads | P1 | 0.5 | spring.threads.virtual.enabled=true with a default or tiny HikariCP maximum-pool-size (connection pool exhaustion) | manual |
| SB4-029 | `vt-synchronized-blocking` | virtual-threads | P2 | 0.5 | synchronized block or method containing blocking calls (carrier pinning on JDK 21–23; serialized virtual threads everywhere) | manual |
| SB4-030 | `vt-threadlocal-footprint` | virtual-threads | P2 | 0.5 | ThreadLocal / MDC / static formatter usage that multiplies memory or leaks context under virtual threads | manual |
| SB4-031 | `vt-fixed-thread-pool` | virtual-threads | P2 | 0.5 | Platform-thread pool used for I/O-bound work while virtual threads are (or will be) enabled | manual |
| SB4-032 | `compiler-parameters-flag` | framework | P0 | 0.1 | @RequestParam/@PathVariable without explicit name and no -parameters compiler flag (parameter names are no longer discovered) | `AddPluginConfiguration` |
| SB4-033 | `framework7-removed-api` | framework | P0 | 0.5 | Spring Framework 7 removed 6.x deprecations (Netty4ClientHttpRequestFactory, LocalVariableTableParameterNameDiscoverer, setUseSuffixPatternMatch, ...) | `UpgradeSpringFramework_7_0` |
| SB4-034 | `direct-autoconfigure-dependency` | starters | P1 | 0.3 | Direct dependency on spring-boot-autoconfigure (auto-configuration was split into per-technology modules) | `UpgradeSpringBoot_4_0` |
| SB4-035 | `jackson3-enum-features` | jackson | P0 | 0.2 | Enum (de)serialization feature constants moved to tools.jackson.databind.cfg.EnumFeature | `sb4-jackson-3` |

## JDK 8 → 21/25 runtime rules in detail

The `JDK-*` rules exist because the JDK upgrade is the step that compiles, passes unit tests and then fails on the
first real start. Each rule is deterministic (regex over a comment-free view of the file plus a few project facts) and
has a negative test proving that clean JDK 21/25 code stays silent.

| Rule | What it detects | Where |
|---|---|---|
| `JDK-001` | `EnableAutoConfiguration=` under `META-INF/spring.factories`: Boot 3.0 stopped reading it, the listed classes are never loaded and nothing reports it (move them to `META-INF/spring/…AutoConfiguration.imports`). | `spring.factories` |
| `JDK-002` | 30 HotSpot flags that no longer exist on JDK 21/25 — the CMS family (JEP 363), `PermSize`/`MaxPermSize` (JEP 122), legacy GC/class-loading logging (JEP 158), `AggressiveOpts`, `UseBiasedLocking` (JEP 374), `UseSplitVerifier`. Flags the JVM rejects are P0; the two logging aliases it only warns about are P1. | Dockerfiles, `*.sh`, `jvm.options`, `Procfile`, YAML `JAVA_OPTS`/`JAVA_TOOL_OPTIONS` |
| `JDK-003` | `javax.xml.bind`, `javax.xml.ws`, `javax.jws`, `javax.activation`, `javax.corba`/`org.omg` (JEP 320) and the never-supported `sun.misc.BASE64Encoder`/`Decoder`, `com.sun.image.codec`; plus the Java EE API artifacts in the POM (`jaxb-api` below 2.3 is P0). | Java, `pom.xml` |
| `JDK-004` | `SecurityManager`, `AccessController`/`PrivilegedAction` (JEP 411, disabled by JEP 486 in JDK 24) and `Thread.stop()` (throws since JDK 19) / `suspend()` / `resume()` (removed in JDK 20). | Java |
| `JDK-005` | `sun.misc.Unsafe` memory/field access, `getUnsafe()`, the `theUnsafe` idiom and `objectFieldOffset` (JEP 471 deprecation, JEP 498 terminal warning). | Java |
| `JDK-006` | `setAccessible(true)` / `trySetAccessible` in a project whose launch files carry no `--add-opens` (JEP 403), and `Class.forName("sun.*")` that no flag fixes. | Java + launch files |
| `JDK-007` | `SimpleDateFormat` and `DateFormat.get*Instance` with the implicit default locale or `Locale.CHINA`/`CHINESE`: CLDR (JEP 252) renders zh_CN differently from the JDK 8 JRE data. | Java |
| `JDK-008` | `new String(bytes)`, `getBytes()`, `new FileReader/FileWriter/InputStreamReader/OutputStreamWriter` without a charset and `Charset.defaultCharset()`: the default became UTF-8 in JDK 18 (JEP 400). | Java |
| `JDK-009` | Lombok < 1.18.30, `com.alibaba:fastjson` 1.x, `cglib`, ASM < 9.5, Groovy < 4, Javassist < 3.29, Kryo < 5.4, Byte Buddy < 1.14.9 — libraries that read or write class files and fail on JDK 21/25. Unversioned Lombok under a Boot 2.x parent counts as old. | `pom.xml` |
| `JDK-010` | `finalize()` overrides (JEP 421). | Java |
| `JDK-011` | `new Integer/Long/Double/Boolean/Byte/Short/Float/Character(...)` (JEP 390). | Java |
| `JDK-012` | `javax.annotation.PostConstruct/PreDestroy/Resource/Generated/Nullable`: Boot 3+ only processes `jakarta.annotation`, so the javax lifecycle callbacks are never invoked; JSR-305 has no successor (use jspecify). Also flags `javax.annotation-api` and `jsr305` in the POM. | Java, `pom.xml` |
| `JDK-013` | `-XX:+UseCGroupMemoryLimitForHeap` (JVM refuses to start, P0) and a hardcoded `-Xmx` in a containerised project with no `-XX:MaxRAMPercentage` anywhere (P1). | Dockerfiles, scripts, YAML |
| `JDK-014` | `new URL(...)` constructors, deprecated since JDK 20 (use `URI.create(spec).toURL()`). | Java |
| `JDK-015` | `jdk.nashorn.*` imports and `getEngineByName("nashorn"/"javascript"/"js"/"ecmascript")`: Nashorn was removed in JDK 15 (JEP 372), the lookup returns null. | Java |
| `JDK-016` | `javax.xml.soap`, `sun.reflect.Reflection`, `sun.nio.ch.DirectBuffer` and `com.sun.xml.internal.*`: removed from the JDK (JEP 320) or strongly encapsulated (JEP 261). | Java |
| `JDK-017` | `-XX:+UseZGC` without `-XX:+ZGenerational` (JDK 21 runs non-generational, JEP 439; 23+ generational, JEP 474) and `-XX:-ZGenerational` (ignored since JDK 24, JEP 490). | Dockerfiles, scripts, YAML |
| `JDK-018` | `java.util.Date`, static `SimpleDateFormat`/`DateFormat` fields and formatters held in singleton bean fields (mutable, not thread-safe, default time zone). | Java |
| `JDK-019` | `<source>1.8</source>`/`<target>8</target>` and `maven.compiler.source/target` (no `--release` guard, JEP 247), `java.version`/`release` below 17, `maven-compiler-plugin` < 3.11 and `maven-surefire-plugin` < 3.0 (including versions inherited from a Boot 2.x parent), and `FROM` images carrying a JDK below 21 (P0 when the build already targets a newer release). | `pom.xml`, Dockerfiles |
| `JDK-020` | `System.exit` in service code (skips graceful shutdown and `@PreDestroy`), `Runtime.getRuntime().exec(String)` (deprecated since JDK 18), `runFinalizersOnExit` (removed in JDK 11) and `runFinalization` (JEP 421). | Java |

Launch files are read with comments removed (`#` lines in Dockerfiles and scripts, YAML comments), so a commented-out
flag never fires; only flags that abort startup are P0.

## OpenRewrite recipes (`sb4-recipes/recipes`)

The mechanical part of the findings is automated by YAML recipes (`io.quietstack.sb4recipes.*`). Every file starts
with a header listing the exact version assumptions — **verify them against your target OpenRewrite BOM** before
running, since Spring Boot 4.0 → 4.x minors keep moving property names and packages.

| Recipe | Automates |
|---|---|
| `sb4-preflight-boot35` | Last 3.x step: Boot 3.5 latest + Java 17 baseline (run first) |
| `sb4-starters` | SB4-001..004 starter renames and removals |
| `sb4-jackson-3` | SB4-008/009/011/014 package and type moves, `JsonMapper.builder()` |
| `sb4-mockito-bean` | SB4-015/016 `@MockitoBean` / `@MockitoSpyBean`, SB4-005 json-path dependency |
| `sb4-properties` | SB4-027 moved / removed keys in `*.properties` |
| `sb4-security-7` | SB4-023 matcher types (DSL chains stay manual: SB4-017..021 are emitted as review cards) |
| `sb4-hibernate-7` | SB4-025/026 dependency and property cleanups |
| `sb4-toolchain-jdk25` | Java 21 baseline with `-parameters` (bump to 25 with your `rewrite-migrate-java` version); the JDK rules point at `UpgradeToJava21`, `Java8toJava21`, `JakartaEE10`, `UpgradeSpringBoot_3_0`, `UpgradeDependencyVersion` and `UpgradePluginVersion` from the public OpenRewrite artifacts |
| `sb4-all` | The chain above in wave order |

```bash
mvn -B org.openrewrite.maven:rewrite-maven-plugin:REWRITE_MAVEN_VERSION:dryRun \
  -Drewrite.recipeArtifactCoordinates=org.openrewrite.recipe:rewrite-spring:REWRITE_SPRING_VERSION \
  -Drewrite.activeRecipes=io.quietstack.sb4recipes.sb4-starters
```

Export all recipes with `sb4scan recipes export --dir openrewrite/recipes`.

## Embedding `sb4-core`

`sb4-core` has **no runtime dependencies** and is compiled with `--release 21`, so an IntelliJ Platform plugin can
embed it unchanged: call `Scanner.scan(Path root, String displayTarget)` or `Scanner.scan(Path root, String displayTarget, ScanProfile)`
and hand the `ScanResult` to `JsonRenderer`, `MarkdownRenderer` or `HtmlRenderer`. Rules implement `Rule` and receive a
`ScanContext` (project, derived facts, file); they never touch the UI, the network or the filesystem outside the scanned root.

```java
ScanResult result = new Scanner().scan(Path.of("path/to/app"), "path/to/app", ScanProfile.JDK8_TO_25);
Files.writeString(Path.of("findings.json"), JsonRenderer.render(result));
```

## How detection works

- `pom.xml` is parsed with JDK StAX (namespaces, profiles, `dependencyManagement`, plugin configuration, line numbers;
  DTDs and external entities are disabled). `${property}` versions resolve against the POM's own properties; inherited
  ones are treated as unknown unless the Boot parent version settles the question.
- Java files are scanned on a comment- and string-literal-stripped view, so `// TODO drop @MockBean` and
  `"antMatchers("` never produce findings; import lines and usage lines are both reported. A few JDK rules consult the
  raw line on purpose (a `"theUnsafe"` or `"nashorn"` literal, an empty `getBytes()` argument list).
- `META-INF/spring.factories` is parsed as properties (continuation lines honoured) and only the
  `EnableAutoConfiguration` key is reported; `ApplicationListener` and friends keep working in Boot 3/4.
- Launch files (`Dockerfile*`, `*.sh`, `jvm.options`, `Procfile`) and YAML manifests are read comment-free; `-XX:` flags
  are matched by name so `+Flag`, `-Flag` and `Flag=value` forms all resolve, and `--add-opens`/`-XX:MaxRAMPercentage`
  are looked up project-wide so a flag in the manifest satisfies a finding in the script.
- `application*.{yml,yaml,properties}` are flattened to dotted keys with line numbers; multi-document YAML and
  continuation lines are handled.
- Repository facts (Boot parent, `-parameters`, virtual threads, HikariCP pool size, JDBC/Jackson usage, declared
  dependencies, compiler release) are derived once and shared by every rule.
- Effort: `Σ findings × unit hours + modules × 4 h + guards × 2 h + 8 h CI wave`, then × 1.2 contingency ÷ 8 h.
  One regression guard is counted per rule that produced a P0 or P1 finding. The number sizes the programme; it
  is not a quote.

## Development

```bash
mvn -B clean test package          # 55 rules, 2 tests each + parser/estimator/renderer/golden tests
java -jar sb4-cli/target/sb4-cli-0.2.0-shaded.jar scan samples/boot32-vulnerable --out samples/expected-output
java -jar sb4-cli/target/sb4-cli-0.2.0-shaded.jar scan samples/jdk8-legacy-service --out samples/expected-jdk8-output
                                   # regenerate the golden files after an intentional rule change
sb4scan facts                      # facts table (incl. removed JVM flags verified on JDK 25); re-check before an audit
```

Module layout: `sb4-core` (scanner, rules, estimator, renderers), `sb4-recipes` (OpenRewrite YAML + catalog),
`sb4-cli` (picocli entry point, shaded uber-jar), `samples/boot32-vulnerable` (golden Boot 3.2 fixture),
`samples/jdk8-legacy-service` (golden JDK 8 + Boot 2.7 fixture), `samples/expected-output` and
`samples/expected-jdk8-output` (committed reports).

## Disclaimer

The rules are **static readiness heuristics**. They tell you where a JDK 21/25 / Spring Boot 4 / Framework 7 / Security 7 /
Jackson 3 / Hibernate 7 upgrade is likely to break or silently change behaviour; they do not prove that it will.
Pair every wave with the full test suite, a compile probe on a throwaway branch and a canary release. Version
sensitive facts (property names, package moves, JVM flag behaviour) carry a `Verified on` date and drift with Boot
minor releases and JDK updates — run `sb4scan facts` and cross-check the official migration guides before relying on them.

## Privacy

Reports reference files by path relative to the scan root and never contain absolute paths, host names or
environment details; the scanner performs no network access and reads only the directory you point it at.

## License

MIT — see [LICENSE](LICENSE). The OpenRewrite recipe files under `sb4-recipes/recipes/` carry an
`Apache-2.0` SPDX header so they can be dropped into Apache-licensed builds. Spring, Jackson, Hibernate and
OpenRewrite are trademarks of their respective owners; this project is not affiliated with them.
