# Executive Summary — Spring Boot 4 Readiness

Scan target: `samples/jdk8-legacy-service` · Generated: 2026-12-19T15:57:19.606333Z · Tool: sb4-upgrade-scanner 0.2.0 · Rules: 55 (profile: all) · Facts verified on: 2026-12-19

## Verdict

**NO-GO** until all 47 P0 blockers are closed.

## Severity counts

| Severity | Count | Meaning |
|---|---|---|
| P0 | 47 | Compile failure or context cannot start |
| P1 | 59 | Compiles, but runtime behaviour changes |
| P2 | 11 | Maintenance risk or deprecated API |
| **Total** | **117** | across 18 files |

## P0 blockers (by rule)

| Rule | Title | Files | Occurrences |
|---|---|---|---|
| JDK-001 `spring-factories-autoconfiguration` | META-INF/spring.factories still registers auto-configurations under EnableAutoConfiguration (silently dropped since Boot 3) | 1 | 1 |
| JDK-002 `jvm-flags-removed` | JVM flags removed before JDK 21 in Dockerfiles, launch scripts and manifests (CMS, PermGen, legacy GC logging) | 3 | 15 |
| JDK-003 `jdk8-ee-internal-packages` | Java EE packages and JDK 8 internals removed from the JDK (javax.xml.bind, javax.xml.ws, javax.activation, CORBA, sun.misc.BASE64*, com.sun.image.codec) | 3 | 6 |
| JDK-004 `security-manager-thread-stop` | SecurityManager / AccessController (JEP 411, disabled by JEP 486) and Thread.stop()/suspend()/resume() | 1 | 7 |
| JDK-005 `sun-misc-unsafe` | Direct sun.misc.Unsafe memory and field access (JEP 471 deprecation, JEP 498 terminal warnings in JDK 24) | 1 | 5 |
| JDK-009 `legacy-bytecode-libraries` | Bytecode/reflection libraries incompatible with JDK 21/25 (Lombok < 1.18.30, fastjson 1.x, cglib, ASM < 9.5, Groovy < 4, Javassist < 3.29, Kryo < 5.4, Byte Buddy < 1.14.9) | 1 | 7 |
| JDK-012 `javax-annotation-remnants` | javax.annotation.PostConstruct/PreDestroy/Resource/Generated/Nullable (left the JDK in 11; Boot 3+ only processes jakarta.annotation, JSR-305 has no successor) | 1 | 3 |
| JDK-013 `jvm-container-memory` | Container JVM memory misconfiguration: removed -XX:+UseCGroupMemoryLimitForHeap, or a hardcoded -Xmx with no -XX:MaxRAMPercentage | 1 | 1 |
| SB4-015 `mock-bean-removed` | @MockBean was removed in Spring Boot 4; use @MockitoBean | 1 | 2 |

## Effort estimate

- Findings effort: 40.1 h · module overhead: 4.0 h (1 module(s)) · regression guards: 46.0 h (23 guards) · CI wave: 8.0 h
- Subtotal 98.1 h × 1.2 contingency ÷ 8 h/person-day
- **14.7 person-days** (range 13.2–16.9), excluding product decisions and code review

## Remediation waves

| Wave | Goal | Exit criteria | Est. days |
|---|---|---|---|
| W0 Prep | Measurable baseline | `mvn -B verify` green; sb4-upgrade-scanner in CI as a warning job; regression guards written | 6.8 |
| W1 Boot 3.5 latest + JDK 21 baseline | Last 3.x step | Parent at 3.5.x; `spring-boot-properties-migrator` reports zero deprecated keys (SB4-026/027); release 21, removed JVM flags/APIs gone, `spring.factories` migrated (JDK-001..020) | 4.9 |
| W2 Boot 4.0 → 4.x + Jackson 3 | Compile + context start | Starters renamed (SB4-001..004), Jackson 3 imports/APIs done (SB4-008..014, 035), `@MockitoBean` everywhere (SB4-015/016) | 0.5 |
| W3 Spring Security 7 | Authorization parity | Lambda DSL only (SB4-017..023); MockMvc authz matrix green per chain | 0.0 |
| W4 Java 25 + virtual threads | Runtime | Pool sized, ThreadLocal/MDC cleaned, platform pools justified (SB4-028..031) | 0.1 |

## Findings by category

| Category | P0 | P1 | P2 | Wave |
|---|---|---|---|---|
| Starters & packaging | 0 | 1 | 0 | W2 |
| Testing | 2 | 0 | 0 | W2 |
| Hibernate 7 / JPA | 0 | 0 | 2 | W1 |
| Jakarta EE 11 | 0 | 7 | 0 | W1 |
| JDK 8 → 21/25 runtime | 45 | 50 | 8 | W1 |
| Configuration properties | 0 | 1 | 0 | W1 |
| Virtual threads & Java 25 | 0 | 0 | 1 | W4 |

## Per-file concentration

| File | P0 | P1 | P2 |
|---|---|---|---|
| `Dockerfile` | 2 | 2 | 0 |
| `Dockerfile.jdk21` | 0 | 2 | 0 |
| `Procfile` | 3 | 1 | 0 |
| `deploy/k8s/deployment.yaml` | 0 | 3 | 0 |
| `pom.xml` | 8 | 9 | 0 |
| `src/main/java/com/example/billing/config/BillingAutoConfiguration.java` | 3 | 4 | 4 |
| `src/main/java/com/example/billing/model/Invoice.java` | 4 | 4 | 0 |
| `src/main/java/com/example/billing/security/LegacyPolicyEnforcer.java` | 7 | 0 | 0 |
| `src/main/java/com/example/billing/service/InvoiceService.java` | 1 | 12 | 2 |
| `src/main/java/com/example/billing/service/PdfExportService.java` | 5 | 5 | 0 |
| `src/main/java/com/example/billing/service/SapClient.java` | 0 | 8 | 0 |
| `src/main/java/com/example/billing/service/TemplateScriptService.java` | 0 | 3 | 0 |
| `src/main/java/com/example/billing/util/FieldAccessor.java` | 0 | 1 | 0 |
| `src/main/java/com/example/billing/web/InvoiceController.java` | 0 | 1 | 3 |
| `src/main/resources/META-INF/spring.factories` | 1 | 0 | 0 |
| `src/main/resources/application.yml` | 0 | 1 | 2 |
| `src/test/java/com/example/billing/service/InvoiceServiceTest.java` | 2 | 1 | 0 |
| `start.sh` | 11 | 2 | 0 |

> Static readiness heuristics: pair every wave with the full test suite and a compile probe on a throwaway branch.
