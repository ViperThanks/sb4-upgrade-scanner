# Executive Summary — Spring Boot 4 Readiness

Scan target: `samples/gradle-boot3-service` · Generated: 2026-12-19T19:29:51.217690Z · Tool: sb4-upgrade-scanner 0.3.0 · Rules: 55 (profile: all) · Facts verified on: 2026-12-19

## Verdict

**NO-GO** until all 20 P0 blockers are closed.

## Severity counts

| Severity | Count | Meaning |
|---|---|---|
| P0 | 20 | Compile failure or context cannot start |
| P1 | 24 | Compiles, but runtime behaviour changes |
| P2 | 5 | Maintenance risk or deprecated API |
| **Total** | **49** | across 8 files |

## P0 blockers (by rule)

| Rule | Title | Files | Occurrences |
|---|---|---|---|
| JDK-003 `jdk8-ee-internal-packages` | Java EE packages and JDK 8 internals removed from the JDK (javax.xml.bind, javax.xml.ws, javax.activation, CORBA, sun.misc.BASE64*, com.sun.image.codec) | 1 | 1 |
| JDK-009 `legacy-bytecode-libraries` | Bytecode/reflection libraries incompatible with JDK 21/25 (Lombok < 1.18.30, fastjson 1.x, cglib, ASM < 9.5, Groovy < 4, Javassist < 3.29, Kryo < 5.4, Byte Buddy < 1.14.9) | 1 | 3 |
| JDK-012 `javax-annotation-remnants` | javax.annotation.PostConstruct/PreDestroy/Resource/Generated/Nullable (left the JDK in 11; Boot 3+ only processes jakarta.annotation, JSR-305 has no successor) | 1 | 1 |
| SB4-003 `starter-undertow-removed` | spring-boot-starter-undertow was removed: Boot 4 does not support Undertow | 1 | 1 |
| SB4-008 `jackson2-imports` | Jackson 2 imports (com.fasterxml.jackson.databind/core/datatype) do not exist in Jackson 3 | 1 | 2 |
| SB4-009 `jackson2-object-mapper-construction` | new ObjectMapper() is not available in Jackson 3 (ObjectMapper is immutable; build a JsonMapper) | 1 | 1 |
| SB4-015 `mock-bean-removed` | @MockBean was removed in Spring Boot 4; use @MockitoBean | 1 | 2 |
| SB4-017 `security-authorize-requests` | authorizeRequests() was removed in Spring Security 7 | 1 | 1 |
| SB4-018 `security-ant-matchers` | antMatchers()/mvcMatchers()/regexMatchers() were removed in Spring Security 7 | 1 | 2 |
| SB4-019 `security-and-chaining` | and() chaining was removed in Spring Security 7 | 1 | 3 |
| SB4-021 `security-noarg-configurer-chaining` | No-arg configurer methods (csrf(), formLogin(), httpBasic(), ...) were removed in Spring Security 7 | 1 | 3 |

## Effort estimate

- Findings effort: 14.1 h · module overhead: 4.0 h (1 module(s)) · regression guards: 54.0 h (27 guards) · CI wave: 8.0 h
- Subtotal 80.1 h × 1.2 contingency ÷ 8 h/person-day
- **12.0 person-days** (range 10.8–13.8), excluding product decisions and code review

## Remediation waves

| Wave | Goal | Exit criteria | Est. days |
|---|---|---|---|
| W0 Prep | Measurable baseline | `mvn -B verify` green; sb4-upgrade-scanner in CI as a warning job; regression guards written | 7.8 |
| W1 Boot 3.5 latest + JDK 21 baseline | Last 3.x step | Parent at 3.5.x; `spring-boot-properties-migrator` reports zero deprecated keys (SB4-026/027); release 21, removed JVM flags/APIs gone, `spring.factories` migrated (JDK-001..020) | 0.7 |
| W2 Boot 4.0 → 4.x + Jackson 3 | Compile + context start | Starters renamed (SB4-001..004), Jackson 3 imports/APIs done (SB4-008..014, 035), `@MockitoBean` everywhere (SB4-015/016) | 1.0 |
| W3 Spring Security 7 | Authorization parity | Lambda DSL only (SB4-017..023); MockMvc authz matrix green per chain | 0.5 |
| W4 Java 25 + virtual threads | Runtime | Pool sized, ThreadLocal/MDC cleaned, platform pools justified (SB4-028..031) | 0.2 |

## Findings by category

| Category | P0 | P1 | P2 | Wave |
|---|---|---|---|---|
| Starters & packaging | 1 | 4 | 0 | W2 |
| Jackson 3 | 3 | 6 | 0 | W2 |
| Spring Security 7 | 9 | 0 | 0 | W3 |
| Testing | 2 | 0 | 0 | W2 |
| Hibernate 7 / JPA | 0 | 0 | 1 | W1 |
| Jakarta EE 11 | 0 | 1 | 0 | W1 |
| JDK 8 → 21/25 runtime | 5 | 8 | 3 | W1 |
| Configuration properties | 0 | 3 | 0 | W1 |
| Virtual threads & Java 25 | 0 | 2 | 1 | W4 |

## Per-file concentration

| File | P0 | P1 | P2 |
|---|---|---|---|
| `Dockerfile` | 0 | 4 | 0 |
| `build.gradle.kts` | 5 | 5 | 0 |
| `src/main/java/com/example/shipping/ShippingApplication.java` | 1 | 3 | 2 |
| `src/main/java/com/example/shipping/config/JacksonConfig.java` | 3 | 6 | 0 |
| `src/main/java/com/example/shipping/config/SecurityConfig.java` | 9 | 0 | 0 |
| `src/main/java/com/example/shipping/service/ShipmentService.java` | 0 | 1 | 1 |
| `src/main/resources/application.yml` | 0 | 5 | 2 |
| `src/test/java/com/example/shipping/ShippingApplicationTests.java` | 2 | 0 | 0 |

> Static readiness heuristics: pair every wave with the full test suite and a compile probe on a throwaway branch.
