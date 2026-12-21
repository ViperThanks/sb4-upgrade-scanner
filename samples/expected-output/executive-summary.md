# Executive Summary — Spring Boot 4 Readiness

Scan target: `samples/boot32-vulnerable` · Generated: 2026-12-21T04:13:36.859889Z · Tool: sb4-upgrade-scanner 0.3.1 · Rules: 57 (profile: all) · Facts verified on: 2026-12-19

## Verdict

**NO-GO** until all 37 P0 blockers are closed.

## Severity counts

| Severity | Count | Meaning |
|---|---|---|
| P0 | 37 | Compile failure or context cannot start |
| P1 | 47 | Compiles, but runtime behaviour changes |
| P2 | 10 | Maintenance risk or deprecated API |
| **Total** | **94** | across 15 files |

## P0 blockers (by rule)

| Rule | Title | Files | Occurrences |
|---|---|---|---|
| SB4-003 `starter-undertow-removed` | spring-boot-starter-undertow was removed: Boot 4 does not support Undertow | 1 | 1 |
| SB4-008 `jackson2-imports` | Jackson 2 imports (com.fasterxml.jackson.databind/core/datatype) do not exist in Jackson 3 | 3 | 7 |
| SB4-009 `jackson2-object-mapper-construction` | new ObjectMapper() is not available in Jackson 3 (ObjectMapper is immutable; build a JsonMapper) | 1 | 1 |
| SB4-015 `mock-bean-removed` | @MockBean was removed in Spring Boot 4; use @MockitoBean | 2 | 5 |
| SB4-016 `spy-bean-removed` | @SpyBean was removed in Spring Boot 4; use @MockitoSpyBean | 1 | 2 |
| SB4-017 `security-authorize-requests` | authorizeRequests() was removed in Spring Security 7 | 2 | 2 |
| SB4-018 `security-ant-matchers` | antMatchers()/mvcMatchers()/regexMatchers() were removed in Spring Security 7 | 2 | 3 |
| SB4-019 `security-and-chaining` | and() chaining was removed in Spring Security 7 | 2 | 6 |
| SB4-020 `security-configurer-adapter` | WebSecurityConfigurerAdapter was removed in Spring Security 7 | 1 | 2 |
| SB4-021 `security-noarg-configurer-chaining` | No-arg configurer methods (csrf(), formLogin(), httpBasic(), ...) were removed in Spring Security 7 | 2 | 4 |
| SB4-022 `security-removed-api` | User.withDefaultPasswordEncoder(), ignoringAntMatchers() and other 6.x deprecations were removed in Security 7 | 2 | 2 |
| SB4-035 `jackson3-enum-features` | Enum (de)serialization feature constants moved to tools.jackson.databind.cfg.EnumFeature | 1 | 2 |

## Effort estimate

- Findings effort: 28.1 h · module overhead: 4.0 h (1 module(s)) · regression guards: 60.0 h (30 guards) · CI wave: 8.0 h
- Subtotal 100.1 h × 1.2 contingency ÷ 8 h/person-day
- **15.0 person-days** (range 13.5–17.3), excluding product decisions and code review

## Remediation waves

| Wave | Goal | Exit criteria | Est. days |
|---|---|---|---|
| W0 Prep | Measurable baseline | `mvn -B verify` green; sb4-upgrade-scanner in CI as a warning job; regression guards written | 8.5 |
| W1 Boot 3.5 latest + JDK 21 baseline | Last 3.x step | Parent at 3.5.x; `spring-boot-properties-migrator` reports zero deprecated keys (SB4-026/027); release 21, removed JVM flags/APIs gone, `spring.factories` migrated (JDK-001..020) | 0.5 |
| W2 Boot 4.0 → 4.x + Jackson 3 | Compile + context start | Starters renamed (SB4-001..004), Jackson 3 imports/APIs done (SB4-008..014, 035), `@MockitoBean` everywhere (SB4-015/016) | 1.6 |
| W3 Spring Security 7 | Authorization parity | Lambda DSL only (SB4-017..023); MockMvc authz matrix green per chain | 1.3 |
| W4 Java 25 + virtual threads | Runtime | Pool sized, ThreadLocal/MDC cleaned, platform pools justified (SB4-028..031) | 0.6 |

## Findings by category

| Category | P0 | P1 | P2 | Wave |
|---|---|---|---|---|
| Starters & packaging | 1 | 4 | 2 | W2 |
| Jackson 3 | 10 | 18 | 0 | W2 |
| Spring Security 7 | 19 | 3 | 0 | W3 |
| Testing | 7 | 2 | 0 | W2 |
| Hibernate 7 / JPA | 0 | 3 | 4 | W1 |
| JDK 8 → 21/25 runtime | 0 | 2 | 2 | W1 |
| Configuration properties | 0 | 8 | 0 | W1 |
| Virtual threads & Java 25 | 0 | 7 | 2 | W4 |

## Per-file concentration

| File | P0 | P1 | P2 |
|---|---|---|---|
| `pom.xml` | 1 | 3 | 0 |
| `src/main/java/com/example/orders/actuator/OrdersHealthIndicator.java` | 0 | 0 | 2 |
| `src/main/java/com/example/orders/config/ApiSecurityConfig.java` | 6 | 0 | 0 |
| `src/main/java/com/example/orders/config/JacksonConfig.java` | 7 | 15 | 0 |
| `src/main/java/com/example/orders/config/SecurityConfig.java` | 13 | 3 | 0 |
| `src/main/java/com/example/orders/repository/OrderEntity.java` | 0 | 1 | 0 |
| `src/main/java/com/example/orders/repository/ReportRepository.java` | 0 | 1 | 0 |
| `src/main/java/com/example/orders/service/InventoryClient.java` | 2 | 3 | 0 |
| `src/main/java/com/example/orders/service/NotificationService.java` | 0 | 0 | 1 |
| `src/main/java/com/example/orders/service/OrderService.java` | 0 | 7 | 2 |
| `src/main/java/com/example/orders/web/OrderController.java` | 1 | 1 | 0 |
| `src/main/resources/application-prod.properties` | 0 | 3 | 1 |
| `src/main/resources/application.yml` | 0 | 8 | 4 |
| `src/test/java/com/example/orders/OrdersApplicationTests.java` | 5 | 2 | 0 |
| `src/test/java/com/example/orders/web/OrderControllerIT.java` | 2 | 0 | 0 |

> Static readiness heuristics: pair every wave with the full test suite and a compile probe on a throwaway branch.
