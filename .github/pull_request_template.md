## Summary

What changed and why?

## Changes

- 

## Verification

- [ ] `mvn -B test` (or `mvn -B clean test package`) passes
- [ ] `./scripts/privacy-audit.sh` exits 0
- [ ] CLI smoke scan against a sample fixture succeeds (when CLI/report code changed)
- [ ] Golden outputs under `samples/` regenerated and reviewed (only for intentional rule/output changes)

Commands run and results:

```text
<paste command output summary>
```

## Checklist

- [ ] No secrets, personal paths, internal host names, IP addresses or non-noreply emails
- [ ] No version bump, tag push or release performed in this pull request
- [ ] `CHANGELOG.md` updated under `[Unreleased]` for user-visible changes
- [ ] `samples/` and `action.yml` untouched unless explicitly in scope
