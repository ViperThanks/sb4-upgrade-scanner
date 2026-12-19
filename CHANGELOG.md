# Changelog

All notable changes to this project are documented in this file. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.2.0] - 2026-12-19

### Added

- 20 JDK 8 → 21/25 runtime rules (`JDK-001..JDK-020`, category `jdk`, wave W1) covering the traps that compile and
  pass tests but fail on the first start: `spring.factories` auto-configuration registration dropped by Boot 3,
  30 HotSpot flags removed before JDK 21 in Dockerfiles/scripts/manifests (severity split by whether the JVM rejects
  the flag or only warns), removed Java EE / `sun.misc` / `com.sun.image.codec` packages, SecurityManager /
  AccessController / `Thread.stop`, `sun.misc.Unsafe`, reflection into JDK internals without `--add-opens`, CLDR
  locale shifts, the UTF-8 default charset (JEP 400), legacy bytecode libraries (Lombok, fastjson 1.x, cglib, ASM,
  Groovy, Javassist, Kryo, Byte Buddy), `finalize()`, boxed constructors, `javax.annotation` remnants, container
  memory misconfiguration and removed cgroup flags, deprecated `URL` constructors, Nashorn, strongly encapsulated
  internal APIs, ZGC generational mode drift, legacy date formatting, pinned Maven toolchain and JDK 8 base images,
  and `System.exit` / `Runtime.exec(String)` / finalizer calls. Every rule has a positive and a negative test and
  cites the JEP behind it; JVM flag behaviour was verified on OpenJDK 25.
- File scanning for `META-INF/spring.factories`, `Dockerfile`/`Dockerfile.*`/`*.dockerfile`, `*.sh`, `jvm.options`,
  `Procfile` and the `JAVA_OPTS`/`JAVA_TOOL_OPTIONS` of Kubernetes manifests (comment-free reading, so commented-out
  flags never fire).
- `--profile all|sb4|jdk8-to-25` on `scan` and `rules`; the profile is part of `findings.json` and the reports.
- `sb4scan facts` now lists the removed JVM flags with their JDK 25 behaviour and replacement.
- Second golden fixture `samples/jdk8-legacy-service` (JDK 8 + Boot 2.7 billing service) with committed
  `samples/expected-jdk8-output/`: 117 findings under `all`, 103 under `jdk8-to-25`, 14 under `sb4`.

### Changed

- Rule count 35 → 55; `samples/expected-output` regenerated for `boot32-vulnerable` (92 findings: the 88 Boot 4
  findings plus 4 JDK findings on the shared `SimpleDateFormat`/`Date` code).
- The executive summary's W1 wave is now "Boot 3.5 latest + JDK 21 baseline" and lists the JDK exit criteria.
- Scan summary line prints the profile: `… in <target> [profile=all] · …`.

## [0.1.0] - 2026-12-19

### Added

- `sb4-core`: zero-dependency static analysis library with 35 deterministic rules across starters, Jackson 3,
  testing, Spring Security 7, Jakarta EE 11, Hibernate 7 / JPA, configuration properties, virtual threads and
  Framework 7 toolchain topics; every rule has a positive and a negative unit test.
- `sb4-cli`: picocli entry point (`scan`, `rules`, `facts`, `recipes`) packaged as a shaded uber-jar; exit code
  `2` when `--fail-on` is met; `--format json,md,html` selects the outputs.
- Reports: `findings.json` (sorted, stable `sb4-scan/v1` schema), `executive-summary.md` (verdict, severity
  counts, P0 blockers, person-day estimate, five remediation waves), `findings.md` (one card per finding) and a
  self-contained `report.html` (inline CSS/JS, filterable by severity and category, no CDN).
- `sb4-recipes`: 9 Apache-2.0 OpenRewrite YAML recipes (`sb4-preflight-boot35`, `sb4-starters`, `sb4-jackson-3`,
  `sb4-mockito-bean`, `sb4-properties`, `sb4-security-7`, `sb4-hibernate-7`, `sb4-toolchain-jdk25`, `sb4-all`)
  with version-assumption headers and a real-YAML validation test.
- `samples/boot32-vulnerable`: golden Boot 3.2 fixture (88 findings) and committed `samples/expected-output/`
  re-verified on every build.
- Effort estimator (unit hours × findings + module overhead + regression guards + CI wave, × 1.2 contingency)
  and `sb4scan facts` dump of the version-sensitive tables (`Verified on` date).
