# Development Quick Reference

Routine build and device commands for agents and daily development. See [DEVELOPMENT.md](../DEVELOPMENT.md) for initial setup, devcontainer internals, and troubleshooting. Project constraints live in [AGENTS.md](../AGENTS.md).

## Environment rules

- Run Gradle commands from the repository root using `./gradlew`, never system Gradle. The app module is `app/`.
- The SDK resolves from `ANDROID_HOME`/`ANDROID_SDK_ROOT`. Do **not** create `local.properties`: one `sdk.dir` cannot be valid in both the shared host and devcontainer workspaces.
- The host owns the only adb server. Containers connect through the host-adb bridge; never start or kill an adb server inside the container. Local builds use adb directly on the host.
- Debug builds use the checked-in `app/debug.keystore` so APKs from either plane are update-compatible. **Never use it for release builds.**

## Start the devcontainer and adb

Follow these steps in order. Docker brings bridge interfaces up only after the container has started.

1. **On the host**, start adb and connect a device or emulator:

   ```bash
   adb start-server
   adb devices -l
   android emulator start papertrail-api33  # Optional; use a physical device instead if preferred
   ```

2. Open or reopen the repository in the devcontainer with your editor's Dev Containers command.
3. **On the host, after the container has started**, start the bridge forwarders:

   ```bash
   scripts/host-adb-bridge.sh
   ```

   The script is idempotent. Use `scripts/host-adb-bridge.sh --status` to inspect forwarders and `scripts/host-adb-bridge.sh --stop` to stop them.
4. **In the devcontainer**, confirm that the host device is visible:

   ```bash
   adb devices -l
   ```

Local, non-container builds skip steps 2–3. Install the module's compile platform and build tools in the host SDK first; see the [full guide](../DEVELOPMENT.md#daily-workflow-and-tooling).

## Build and check

```bash
./gradlew assembleDebug
./gradlew ktlintCheck
./gradlew ktlintFormat
```

`ktlintFormat` modifies files; review and stage the result. Install the staged-file pre-commit check once after cloning (new devcontainers do this automatically):

```bash
pre-commit install --overwrite
```

The hook checks staged `.kt` and `.kts` files but does not format them.

## App versions

Version names and codes come from root `version.properties`. Debug version names append `-debug-<short-commit>`. To prepare a release, edit that file and follow [the versioning workflow](VERSIONING.md); do not edit version fields in `app/build.gradle.kts`.

## Install, launch, and debug

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. Replace `SERIAL` with a serial from `adb devices -l`; omit `-s SERIAL` when only one device is attached.

```bash
adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s SERIAL shell am start -n app.papertrail.reader/.MainActivity
adb -s SERIAL logcat -v threadtime
adb -s SERIAL shell
adb -s SERIAL exec-out screencap -p > /tmp/papertrail-screen.png
```

Zed provides equivalent tasks in `.zed/tasks.json`; those tasks assume a single attached device. The Android CLI skill provides optional install, run, screenshot, and layout-inspection conveniences without changing the host-adb authority model.

## Setup and failures

- [Initial SDK, emulator, device, and devcontainer setup](../DEVELOPMENT.md)
- [Troubleshooting](../DEVELOPMENT.md#troubleshooting)
