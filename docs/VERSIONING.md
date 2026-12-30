# App versioning

## Version source

Edit only root `version.properties` to change the app version. Its integer `major`, `minor`, and `patch` fields define the semantic version. Use semantic-versioning rules: increment patch for compatible fixes, minor for backward-compatible features, and major for incompatible changes; reset lower components to zero when incrementing a higher component.

Gradle derives both Android fields:

- `versionName`: `major.minor.patch`
- `versionCode`: `major * 1_000_000 + minor * 1_000 + patch`

For example, 0.1.0 is version code 1000, 0.1.1 is 1001, and 0.2.0 is 2000. Minor and patch must be between 0 and 999. The derived code must be between 1 and 2,100,000,000; Gradle fails configuration for invalid values.

## Build variants

Release builds use the plain version name, such as `0.1.0`. Debug builds append the seven-character Git HEAD revision:

```text
0.1.0-debug-<short-commit>
```

If Git or repository metadata is unavailable, the debug suffix uses `unknown`. Release versions neither include commit information nor require Git metadata, so source-archive and F-Droid builds remain reproducible. A commit hash does not capture uncommitted edits; commit intended changes before building an APK that will be shared for diagnosis. The About screen reads these values from Android package information automatically.

## Release workflow

1. Update `major`, `minor`, and `patch` in `version.properties` according to the release scope.
2. Review the diff, then run unit tests, lint, and debug/release builds.
3. Verify the release APK reports the expected plain version name and derived version code.
4. Commit the version change with the release changes and tag the verified commit as `vX.Y.Z`, for example `v0.1.0`.
5. Build the distributable release from that tagged commit. Never reuse an older version code for a newer release.
