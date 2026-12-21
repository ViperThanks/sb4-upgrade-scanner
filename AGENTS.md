# AGENTS.md

Repository-level working rules for humans and AI agents contributing to
`sb4-upgrade-scanner`. Keep changes small, deterministic and reproducible.

## Repository map

| Path | Responsibility | Notes |
|---|---|---|
| `sb4-core/` | Scanner engine: project loading, POM/Gradle/YAML/properties parsing, inventory, rules, effort estimator and JSON/Markdown/HTML/SARIF renderers. | Zero runtime dependencies; compiled with `--release 21`. |
| `sb4-cli/` | picocli entry point (`scan`, `rules`, `facts`, `recipes`) packaged as a shaded jar. | Build output: `sb4-cli/target/sb4-cli-<version>-shaded.jar`. |
| `sb4-recipes/` | Catalog of OpenRewrite YAML recipes under `sb4-recipes/recipes/`. | Apache-2.0 SPDX headers; validated by tests. |
| `samples/` | Committed golden fixtures and expected reports (`expected-output`, `expected-jdk8-output`, `expected-gradle-output`). | **Read-only reference fixtures.** Regenerate only for an intentional rule or output change and review the diff. |
| `docs/` | `index.html` browser pre-checker (GitHub Pages) and product EULA. | No CDN, no fonts, no `fetch()`; must stay offline. |
| `scripts/` | Repository maintenance scripts. | `privacy-audit.sh` is the privacy gate. |
| `.github/workflows/` | CI definitions. | Do not restructure existing jobs; add jobs/steps only when required. |
| `action.yml` | Composite GitHub Action definition. | Do not change inputs, outputs or behavior without a release plan. |
| `pom.xml` | Reactor, version and plugin/dependency version pins. | Do not bump versions in foundation/chore work. |
| `CHANGELOG.md` | Keep a Changelog history aligned with release tags. | Update `[Unreleased]` for user-visible changes. |
| `docs/RELEASING.md` | Semver tag, packaging and release checklist. | Follow it for releases; never publish from a regular change PR. |

## Build and test

Requirements: JDK 21+ and Maven 3.9+.

```bash
mvn -B test                         # full unit, renderer, SARIF and golden test suite
mvn -B clean test package           # clean build, tests and shaded CLI jar
mvn -B -q -DskipTests package      # build the CLI jar only
./scripts/privacy-audit.sh          # secrets, hosts, IPs, personal paths, emails
```

CLI smoke check after packaging:

```bash
java -jar sb4-cli/target/sb4-cli-0.3.1-shaded.jar \
  scan samples/boot32-vulnerable --out /tmp/sb4-smoke --format json,md,html,sarif
```

Notes:

- Do not run `mvn install` for routine validation. Prefer `package`/`test`; if
  an isolated local repository is needed, pass
  `-Dmaven.repo.local=/tmp/sb4-m2`.
- Regenerating golden files (only after an intentional rule change):

  ```bash
  J=sb4-cli/target/sb4-cli-0.3.1-shaded.jar
  java -jar $J scan samples/boot32-vulnerable --out samples/expected-output --format json,md,html,sarif
  java -jar $J scan samples/jdk8-legacy-service --out samples/expected-jdk8-output --format json,md,html,sarif
  java -jar $J scan samples/gradle-boot3-service --out samples/expected-gradle-output --format json,md,html,sarif
  ```

## Red lines

- Never commit secrets, tokens, credentials, personal home-directory paths,
  internal host names, IP addresses or non-noreply email addresses. The privacy
  audit must exit `0` before any push.
- Do not modify files under `samples/` unless the task is explicitly about
  fixtures or golden output regeneration.
- Do not change `action.yml` or the existing behavior of
  `.github/workflows/ci.yml`; workflow edits are limited to the required
  privacy-audit job/step unless a release task says otherwise.
- Do not bump the project version, create tags, publish releases, push to a
  remote other than this repository, or merge a pull request outside the
  agreed release flow.
- Do not start, stop, reconfigure or write to host-level production services,
  launch agents or service data directories.
- Keep report artifacts (`*-report/`, `out/`, `openrewrite/`, `.sb4probe/`,
  `target/`, `logs/`) untracked.

## Documentation and changelog

- Keep user-facing docs in English, matching the existing README and Javadoc.
- Javadoc stays English; inline `//` comments may be Chinese to explain conventions and why (AGENT-RULES §3).
- Use `~` or workspace-relative paths in docs and examples; never absolute
  paths or internal machine details.
- Add user-visible changes to `CHANGELOG.md` under `[Unreleased]` and do not
  rename or rewrite released sections.
- Release process: see `docs/RELEASING.md`.
