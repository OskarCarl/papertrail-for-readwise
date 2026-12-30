# ADR-0044: App Versioning

- **Status:** accepted
- **Date:** 2026-12-30
- **Related:** ADR-0026, ADR-0043

## Context

The Android version was hard-coded in the app module, so release upgrades required coordinated manual edits and debug APKs could not be traced to a source revision. Versioning must also remain reproducible for F-Droid source builds without Git metadata.

## Decision

- Keep the semantic version in root `version.properties` as integer `major`, `minor`, and `patch` fields, initialized to **0.1.0**. The release `versionName` is `major.minor.patch`.
- Derive `versionCode` as `major * 1_000_000 + minor * 1_000 + patch`; minor and patch must be 0–999 and the result must be a valid positive Android version code. Thus 0.1.0 uses version code 1000.
- Set the debug suffix to `-debug-<short-head-commit>`. If Git or its metadata is unavailable, use `unknown`; release names never include a suffix or require Git metadata.
- Document semantic-version bumps and release tagging in `docs/VERSIONING.md`. Tag verified release commits as `vX.Y.Z`.

## Consequences

**Positive:** One file controls both version fields, semantic releases automatically receive increasing version codes, and debug APKs identify their source revision.

**Negative:** Releases still require a deliberate version edit and tag. Component ranges constrain the numbering scheme, and a commit hash does not identify uncommitted working-tree changes.

## Alternatives

- **Independent manual name/code values:** Rejected because they can drift or fail to increase.
- **Git tags/`git describe` as the required source:** Rejected because source-archive and F-Droid builds may not contain Git metadata.
