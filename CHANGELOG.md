# Changelog

All notable changes to this project are documented in this file. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.3.0] - 2026-12-19

### Added

- **Gradle support**: `build.gradle`, `build.gradle.kts`, `settings.gradle`, `settings.gradle.kts`,
  `gradle/libs.versions.toml` and `gradle/wrapper/gradle-wrapper.properties` are scanned (`FileKind.GRADLE_BUILD`).
  Dependencies in string, map and version-catalog notation (incl. multi-line calls, `val`/`def`/`ext` placeholders and
  `version.ref`), `plugins {}` / `alias(libs.plugins.…)` / `apply plugin` + `buildscript` classpath declarations and
  toolchain pins are modelled as a `BuildModel` next to the POM, so every `pom.xml` dependency rule fires on Gradle
  with the same message and exact line numbers: `SB4-001..004` and `SB4-034` (starters), `JDK-003` (Java EE API
  artifacts), `JDK-009` (Lombok, fastjson, cglib, ASM, Groovy, Javassist, Kryo, Byte Buddy), `JDK-012`
  (`javax.annotation-api`, `jsr305`), `JDK-019` (`sourceCompatibility`/`targetCompatibility` without `release`,
  toolchains below 17, Gradle wrapper distributions that cannot run on JDK 17/21). Comments are stripped with string
  literals kept; BOM imports and classpaths are not dependencies. Gradle facts flow into the project facts: the Spring
  Boot plugin version replaces the Maven parent, the toolchain/release level becomes `javaRelease`, the applied Boot
  plugin (or `-parameters` in `compilerArgs`) enables `compilerParametersEnabled`.
- **SARIF 2.1.0 output** (`--format sarif`, file `sb4-findings.sarif`): zero-dependency `SarifRenderer` with
  `$schema`/`version`, `tool.driver` identity and the triggered rules (`id`, `shortDescription`, `fullDescription`, `help`,
  `helpUri`, `defaultConfiguration.level` P0 → `error`, P1 → `warning`, P2 → `note`), `results[]` with `ruleId`,
  `ruleIndex`, per-finding `level`, `message.text`, `partialFingerprints` and repository-relative percent-encoded
  `artifactLocation.uri` + `region.startLine` (`uriBaseId` `%SRCROOT%`, `columnKind` `utf16CodeUnits`). Never an
  absolute path; a project without findings yields a valid SARIF with empty `rules`/`results`. Strict structure tests
  (own JSON reader in the test sources) and CLI end-to-end tests.
- **Composite GitHub Action** `action.yml`: `uses: ViperThanks/sb4-upgrade-scanner@v0.3.0` with inputs `path`,
  `profile`, `fail-on`, `upload-sarif`, `java-version`, `version`; downloads the release jar (builds it from the
  checkout when the asset is missing), scans, writes the executive summary to the job summary, uploads the SARIF with
  `github/codeql-action/upload-sarif@v3` and only then applies `fail-on`. Outputs `findings-count`, `p0-count`,
  `p1-count`, `p2-count`, `sarif-path`, `report-dir`.
- **Browser pre-checker** `docs/index.html` (GitHub Pages ready): single file, no CDN, no network. Tabs for `pom.xml`,
  `build.gradle.kts`, `build.gradle`, `libs.versions.toml`, `application.yml`, `Dockerfile` and Java with one-click
  vulnerable samples; the build-file, YAML, Dockerfile and Java rules re-implemented as static heuristics with
  cross-file facts (Boot parent/plugin, `-parameters`, build release), P0/P1/P2 cards with remediation, a HikariCP
  pool-sizing calculator for virtual threads, copy-ready CLI and Action commands, and the 55-rule catalog.
- Third golden fixture `samples/gradle-boot3-service` (Boot 3.2 on the Kotlin DSL with a version catalog, JDK 17
  toolchain, `eclipse-temurin:17-jre` runtime image) with committed `samples/expected-gradle-output/`
  (`findings.json`, `executive-summary.md`, `findings.md`, `report.html`, `sb4-findings.sarif`): 49 findings under
  `all`, 33 under `sb4`, 16 under `jdk8-to-25`. `sb4-findings.sarif` committed for all three fixtures.
- CI runs the CLI on all three fixtures with `--format json,md,html,sarif`, diffs JSON and SARIF against the golden
  files, validates the SARIF structure and the no-network guarantee of `docs/index.html`, and greps tracked files for
  local paths, IPs, credentials and personal emails (the workflow file itself is excluded from the path grep).

### Changed

- `sb4-core` `0.2.0` → `0.3.0` (parent and module POMs, `Version.VERSION`); zero runtime dependencies and
  `maven.compiler.release=21` unchanged. The shaded jar is `sb4-cli-0.3.0-shaded.jar`.
- `PomModel.Dependency`/`Plugin` hoisted to `inventory.Dependency` and `inventory.BuildPlugin`; `BuildModel`
  (POM + Gradle) is what `AbstractPomRule` — now `AbstractBuildFileRule` — reads. `JavaxAnnotationRemnants`,
  `RemovedJavaEePackages` and `PinnedToolchain` handle Gradle files too; `Jackson3PropertyOrdering` can anchor on a
  Gradle build file.
- `ReportFormat` gains `SARIF`; `--format` accepts `json,md,html,sarif`; the default stays `json,md,html`.
- `JDK-019` title/remediation cover the Gradle pins; `JDK-009` names the Gradle plugin in the unversioned-Lombok
  message; `SB4-003` message no longer assumes a Maven profile; `SB4-032` remediation mentions Gradle. README rule
  table regenerated from `RuleCatalog`.
- `samples/expected-output` and `samples/expected-jdk8-output` regenerated with 0.3.0 (tool version and the `JDK-019`
  remediation text are the only content changes; the finding sets are identical).
- CI: the privacy step excludes `.github/` so the workflow's own grep patterns no longer match themselves.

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
