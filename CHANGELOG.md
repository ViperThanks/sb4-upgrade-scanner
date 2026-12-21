# Changelog

All notable changes to this project are documented in this file. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed

- **A non-UTF-8 or UTF-16 file no longer aborts the scan.** `Files.readString` threw `MalformedInputException` on a
  Latin-1 `application.properties` (exit code 1 for the whole repository); files are now decoded leniently (UTF-8 with
  U+FFFD for malformed bytes, UTF-16 through its byte-order mark or an ASCII-heavy zero lane), so ASCII keys, tags and
  code survive untouched. A UTF-8 byte-order mark is stripped before parsing: a BOM in front of `<project>` used to make
  the StAX parser reject the whole POM (every dependency finding lost) and glued itself to the first property key.
- **Unreadable entries are skipped and reported, never fatal.** A directory or file without read permission made
  `Files.walkFileTree` throw `AccessDeniedException`; the loader now records it (`ScanResult.unreadable()`, the CLI
  prints `warning: could not read <path> (<exception>); skipped` on stderr) and keeps scanning the rest of the tree.
  Symbolic links (files, directories, broken) were already skipped and are now covered by tests.
- **JDK-019 no longer fires on commented-out POM elements.** `<!-- <java.version>1.8</java.version> -->`,
  `<!-- <source>1.8</source> -->` and the like were matched by the raw-line regex pass; the pass now runs on a
  line-preserving, comment-free view of the POM (`XmlText.withoutComments`), so live elements keep their exact lines.
- **Gradle string assignments are not dependencies.** `val undertow = "org.springframework.boot:spring-boot-starter-undertow:3.2.12"`,
  `def`/`var`/`ext`/plain assignments and helper calls (`files(...)`, `project(...)`) produced P0 findings because the
  coordinate literal was searched anywhere in the argument list; it must now be the first argument. An
  `exclude(group = …, name = …)` block after a string notation is no longer mistaken for the dependency itself.
- **Gradle multi-line calls resolve every notation.** `implementation(` / `libs.a.b` / `)`, `implementation(` /
  `"g:a:v"` / `)` and named arguments one per line (`group = …`, `name = …`, `version = …`) now yield the dependency
  on the line that carries the coordinate, alias or `group` (previously only the string form was read, aliases and
  map notation were silently dropped). Version-catalog aliases treat dashes, underscores and dots alike, as Gradle's
  type-safe accessors do (`spring_boot_starter_web` → `libs.spring.boot.starter.web` was unresolved before).
- **Text blocks with `"""` no longer swallow the rest of the file.** The Java stripper treated the escaped quote as
  the closing delimiter, so the real closing `"""` opened a new block and every rule went blind after it.
- **SB4-012 anchors on a Spring Boot config file.** The project-level Jackson ordering finding was attached to the
  first YAML/properties file in path order, i.e. `.github/workflows/ci.yml` or a `docker-compose.yml` in most
  repositories; `application*.yml|yaml|properties` and `bootstrap*` are preferred, the first config file remains the
  fallback.
- **Browser pre-checker**: the Maven sample was stored HTML-escaped inside `<script type="text/plain">` (script
  content is raw text, so `&lt;project&gt;` reached the editor and every pom.xml regex missed: "Boot version unknown",
  no dependency findings). Commented-out POM elements no longer fire in the browser either, Gradle multi-line calls
  and underscore aliases resolve like the CLI.

### Added

- Regression tests for adversarial inputs: Latin-1 / UTF-16 (BE and LE, with and without BOM) / UTF-8 BOM files,
  binaries with source-like names, empty and whitespace-only files of every kind, truncated and mismatched XML,
  malformed YAML, symbolic links, unreadable entries and CRLF copies of the three golden fixtures (identical findings
  and line numbers), commented-out POM pins, text-block escapes, Gradle assignments / multi-line calls / alias forms,
  the SB4-012 anchor and the CLI warnings (`ProjectLoaderEdgeCasesTest`, `XmlTextTest`, `InventoryBuilderTest`, plus
  additions to the Gradle, toolchain, JavaText and CLI tests).
- Repository foundation: dependency-free `scripts/privacy-audit.sh` (secrets, internal host names, IP addresses,
  personal paths and non-noreply emails, wired as a CI job), `AGENTS.md` repository map and red lines,
  `docs/RELEASING.md` release checklist, `.github/release.yml`, issue and pull-request templates, and broader
  `.gitignore` coverage for report, OpenRewrite export, probe and log scratch directories.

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
