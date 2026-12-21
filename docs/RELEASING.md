# Releasing

This document covers versioning, tags, packaging and publishing for
`sb4-upgrade-scanner`. Releases are manual and owner-approved; regular pull
requests must not bump the version or push tags.

## Versioning

The project follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html)
with tags of the form `vMAJOR.MINOR.PATCH` (for example `v0.3.0`).

- `MAJOR`: incompatible CLI flags, JSON/SARIF schema breaks or removed rules.
- `MINOR`: new rules, recipes, report formats or CLI capabilities that remain
  backward compatible.
- `PATCH`: bug fixes, false-positive/false-negative corrections and
  documentation or packaging fixes without API changes.

The Maven version in `pom.xml` and every module must equal the tag without the
leading `v`. Pre-releases use `vX.Y.Z-rc.N` and are marked as such in
`CHANGELOG.md`; they are not advertised through the Action's default version.

## Changelog sync

`CHANGELOG.md` is the release-notes source of truth. Follow
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/):

1. Before tagging, move `[Unreleased]` entries into a new
   `## [X.Y.Z] - YYYY-MM-DD` section. Keep entries user-visible and grouped
   under `Added`, `Changed`, `Fixed`, `Deprecated`, `Removed` or `Security`.
2. Leave an empty `[Unreleased]` section at the top for the next cycle.
3. Update the comparison links at the bottom of the file if they are present.
4. The release body on GitHub must mirror the matching changelog section; do not
   publish notes that are absent from `CHANGELOG.md`.

Do not rename or rewrite already released sections.

## Pre-release checklist

Run from the repository root on a clean checkout of `main`:

```bash
git status --short                 # must be clean
mvn -B clean test package          # full test suite + shaded CLI jar
./scripts/privacy-audit.sh         # must exit 0
```

Also confirm:

- `pom.xml` and module versions match the intended `X.Y.Z` (no `SNAPSHOT`).
- The shaded jar exists:
  `sb4-cli/target/sb4-cli-X.Y.Z-shaded.jar`.
- The CLI smoke scan of `samples/boot32-vulnerable` succeeds and produces the
  expected reports.
- `action.yml`'s default `version` input and README version references point to
  the new release.
- Golden outputs under `samples/` are unchanged unless the release intentionally
  changes rule output.

## Packaging and checksums

Packaging uses only the existing Maven build (no separate release script):

```bash
mvn -B clean test package
```

The only published runtime asset is the shaded CLI jar at
`sb4-cli/target/sb4-cli-X.Y.Z-shaded.jar`. The composite Action downloads that
asset from the GitHub Release and falls back to building from the checkout when
missing.

Generate a SHA-256 checksum next to the jar before uploading:

```bash
shasum -a 256 sb4-cli/target/sb4-cli-X.Y.Z-shaded.jar \
  > sb4-cli-X.Y.Z-shaded.jar.sha256
```

There is no signing key or signing script in this repository. Do not commit
private keys or generated keystores; publish the jar and its checksum together
and record the checksum in the release notes so consumers can verify downloads.

## Tag and publish

Only the repository owner performs these steps after the release PR is merged:

```bash
git switch main
git pull --ff-only
VERSION=X.Y.Z
git tag -a "v${VERSION}" -m "Release v${VERSION}"
git push origin "v${VERSION}"
gh release create "v${VERSION}" \
  "sb4-cli/target/sb4-cli-${VERSION}-shaded.jar" \
  "sb4-cli-X.Y.Z-shaded.jar.sha256" \
  --title "v${VERSION}" \
  --notes-file <path-to-release-notes>
```

Use a signed tag (`git tag -s`) when a signing key is configured on the release
machine. Tags are immutable: never force-push or move a published tag; ship a
new patch version instead.

This project does not publish to npm, PyPI, Maven Central or any package
registry. Distribution is GitHub Releases plus the repository Action and Pages
site.

## Post-release verification

1. Check the GitHub Release contains the shaded jar and checksum.
2. Download the asset into a temporary directory and verify it with
   `shasum -a 256 -c sb4-cli-X.Y.Z-shaded.jar.sha256`.
3. Run `java -jar sb4-cli-X.Y.Z-shaded.jar --version` and confirm it reports
   `sb4-upgrade-scanner X.Y.Z`.
4. Confirm the Action resolves the new release asset (a smoke workflow pinned to
   `@vX.Y.Z`).
5. Confirm `CHANGELOG.md` on `main` has the matching dated section.

## Rollback

If a released asset is broken, mark the GitHub Release as a pre-release or
delete the release asset, then publish a fixed patch release. Do not reuse or
move an existing tag. Keep the changelog accurate by documenting the follow-up
fix in a new version.
