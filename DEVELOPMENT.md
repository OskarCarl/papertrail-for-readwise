# Development

## Status and scope

Papertrail is still in the prototyping phase. The Android Gradle module exists at `app/` with the Gradle build root at the repository root (ADR-0028; Kotlin + Jetpack Compose, `compileSdk 36`, `minSdk 29`, `targetSdk 35`; see `app/build.gradle.kts`) and builds both in the devcontainer and locally.

This guide describes the selected hybrid setup: reproducible Android builds in a devcontainer, with the emulator, physical devices, and adb server managed on the host.

Contributors may use any operating system and editor. A devcontainer is optional: contributors who do not use one can install the same build tools locally. No editor-specific plugin is required by the project.

## Setup layout

```text
Editor
   │
   ├── devcontainer: JDK, Android build SDK, Gradle build, language tooling
   │
   └── shared project files/APK
           │
           ▼
       host adb server
        ├── AOSP emulator/AVD
        └── physical device over USB
```

| Responsibility | Host | Devcontainer |
|---|---|---|
| Container runtime and editor | Manual prerequisites | Connection method depends on the editor |
| JDK and Android build SDK | Optional when building locally | Installed and pinned by the image |
| Gradle | Wrapper checked in at `gradlew` (repository root) | Builds use `gradlew`, never system Gradle |
| Emulator and system images | Manual installation and AVD creation | Deliberately not installed |
| Physical device/USB access | Manual device authorization | No USB passthrough |
| adb server | Manual start; sole device authority | Client connects to the host server via the host-adb bridge |
| APK installation and logcat | Always available as a fallback | Available through the host-adb bridge |
| Integrated breakpoint debugging | Depends on the editor | Not included; use adb/logcat |

This split avoids privileged containers, USB device passthrough, emulator display forwarding, and competing adb servers.

## General manual setup

Everything in this section is performed manually by the developer. Shell snippets use POSIX syntax; use the equivalent commands and environment-variable mechanism for the host platform.

### 1. Install host prerequisites

Use the operating system's package manager or official installers for:

| Capability | Purpose |
|---|---|
| Docker or a compatible container runtime | Required only for the devcontainer workflow |
| JDK 17 | Runs host-side Android SDK tools; the devcontainer has its own JDK |
| Hardware virtualization support | Required for practical emulator performance |
| Editor with Dev Containers support | Optional; local builds are also supported |

Android platform-tools (adb) and the emulator are **not** OS-level prerequisites: they are installed via `sdkmanager` in step 3.

Configure the operating system's USB permissions for Android devices and ensure the user can access the container runtime and hardware virtualization. Consult the emulator acceleration guide linked below for platform-specific checks.

Useful checks after installation (the `adb`, `emulator`, `sdkmanager`, and `avdmanager` checks only pass once steps 2–3 are done):

```bash
command -v adb java emulator sdkmanager avdmanager android
docker info                 # or the equivalent for another runtime
adb version
emulator -accel-check
```

Do not run adb through the system administrator account. Doing so can create a separately owned adb server and cause authorization problems.

### 2. Install the Android SDK command-line tools

> **Deprecation notice:** `sdkmanager` is deprecated — the `android` binary in the same cmdline-tools directory is its replacement for package operations (`android sdk`). The classic tools (`sdkmanager`, `avdmanager`) remain fully functional, and this guide uses them for package installation and AVD creation because they share one package-path format. See the [Android CLI documentation](https://d.android.com/tools/agents/android-cli) and the project-local `android-cli` agent skill (`.agents/skills/android-cli/SKILL.md`).

1. Download the command-line tools for the host platform from the [official Android downloads page](https://developer.android.com/studio#command-line-tools-only) and verify the publisher's checksum.
2. Choose a **user-writable** SDK location (for example `$HOME/.android`) and set `ANDROID_HOME` and `ANDROID_SDK_ROOT` to it. The `android` CLI takes a lock file inside the SDK directory and crashes with `AccessDeniedException` if it is not writable.
3. Extract the tools **into the SDK** so the binaries are located at:

```text
$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager
$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager
$ANDROID_HOME/cmdline-tools/latest/bin/android
```

This layout is required, not cosmetic: `avdmanager` derives the SDK root from its own binary location — it resolves symlinks and ignores `ANDROID_HOME`/`ANDROID_SDK_ROOT` — so the tools must physically live inside the SDK they manage.

4. Add the following directories to `PATH` using the host platform's convention:

```text
$ANDROID_HOME/cmdline-tools/latest/bin
$ANDROID_HOME/platform-tools
$ANDROID_HOME/emulator
```

(Fish example: `set -gx ANDROID_HOME $HOME/.android; set -gx ANDROID_SDK_ROOT $ANDROID_HOME; fish_add_path $ANDROID_HOME/cmdline-tools/latest/bin $ANDROID_HOME/platform-tools $ANDROID_HOME/emulator`.)

5. Optionally run `android init` to initialize the CLI environment, and use `android update` to update the CLI itself. A standalone installer for the `android` binary alone also exists; see the `android-cli` skill.

Current cmdline-tools handle license acceptance during install; no separate license step is needed.

> **Telemetry (ADR-0006):** the Android CLI writes usage-metrics spool files by default (under `~/.android/cli/analytics/`). Pass the global `--no-metrics` flag to disable collection.

### 3. Install host runtime packages

The host needs platform-tools, the emulator, the API 33 platform, and runtime system images. The compile SDK and build-tools for the app module are intended to be installed in the devcontainer instead.

Package paths are given in the semicolon format (for example `system-images;android-33;default;x86_64`), which both `sdkmanager` and `avdmanager` accept. Note that current cmdline-tools *display* slash-format paths in listings (for example `system-images/android-33/default/x86_64`); the semicolon form remains valid input, and the newer `android sdk` command uses the slash form.

List available packages and choose a system image matching the host CPU architecture:

```bash
sdkmanager --list
```

Install the host tools and the API 33 AOSP image in one command, replacing `<host-abi>` with the appropriate value from the package list, such as `x86_64` or `arm64-v8a`:

```bash
sdkmanager --install "platform-tools" "emulator" \
  "platforms;android-33" \
  "system-images;android-33;default;<host-abi>"
```

The `default` image is the AOSP choice without Google Play Services. Do **not** substitute `google_apis_playstore`; Papertrail must be tested without GMS per ADR-0005.

Optionally install an API 29 image for minimum-SDK testing:

```bash
sdkmanager --install "system-images;android-29;default;<host-abi>"
```

If platform-tools are installed both by the operating system and the Android SDK, check which adb is selected with `command -v adb` and keep client/server versions compatible. There must be only one host adb server.

### 4. Create and start an AVD

With the SDK layout from step 2, `avdmanager` sees the packages installed in step 3. Create the AVD with the semicolon-format package path; device ids come from `avdmanager list device` and are shared with the CLI profiles (for example `medium_tablet`):

```bash
avdmanager create avd \
  --name papertrail-api33 \
  --package "system-images;android-33;default;<host-abi>" \
  --device "medium_tablet"
```

Start it with the Android CLI (`start` returns when the device is fully booted; stop it with `android emulator stop`):

```bash
android emulator start papertrail-api33
```

> **Wayland note:** the emulator's bundled Qt lacks the `wayland` platform plugin, so a windowed start fails on Wayland sessions with a Qt platform plugin error. Force the X11 plugin (runs through XWayland): `QT_QPA_PLATFORM=xcb android emulator start papertrail-api33`. Alternatively start headless with `android emulator start --headless papertrail-api33`. On X11 sessions no workaround is needed.

An optional `papertrail-api29` AVD can be created the same way using the API 29 image. Alternatively, the AVD can be created once in Android Studio's Device Manager (select the AOSP `default` image); the CLI manages such AVDs the same way.

> **Warning:** `android emulator create <profile>` defaults to Google Play Store images (with GMS), ignores already-installed images, and has no system-image option — do not use it for Papertrail AVDs (ADR-0005).

### 5. Connect a physical device

1. Enable Developer Options and USB debugging on the device.
2. Connect it directly to the host over USB.
3. Start the **host** adb server and inspect devices:

```bash
adb start-server
adb devices -l
```

4. Accept the USB debugging/RSA authorization prompt on the device.
5. Confirm that the device state is `device`, not `unauthorized` or `offline`.

USB authorization and device detection always remain host responsibilities. If the device is absent, check the cable/port, USB mode, operating-system device permissions, and host `adb devices` before investigating the container.

## Devcontainer configuration

The devcontainer automates only the build/environment plane:

| File | Role |
|---|---|
| `.devcontainer/Dockerfile` | Image: pinned JDK 17, pinned Android command-line tools, build SDK packages, non-root user |
| `.devcontainer/devcontainer.json` | Runtime wiring: host-adb bridge address, Gradle cache volume, remote user, ktlint pre-commit hook installation |
| `.devcontainer/adb` | adb client wrapper, installed in the image at `/usr/local/bin/adb` |
| `scripts/host-adb-bridge.sh` | **Host-side** helper that forwards the host adb server to the container network |

Image contents (all pinned):

- Base image `eclipse-temurin:17-jdk-noble`, pinned by multi-arch digest (JDK 17).
- Android command-line tools `commandlinetools-linux-17093898`, pinned by SHA-256 (the download was verified against the publisher's SHA-1 in the official repository XML), installed at `$ANDROID_HOME/cmdline-tools/latest` — the physical layout `avdmanager` requires.
- Build packages `platforms;android-36`, `build-tools;36.0.0`, and `platform-tools` (semicolon format; current cmdline-tools display slash-format paths in listings but accept both), aligned with the app module's `compileSdk 36` / AGP 9.0.1. Revisit these if the module selects a different AGP/compile SDK. Current cmdline-tools accept licenses during install; no separate license step is needed.
- Ktlint CLI 2.0.0 at `/usr/local/bin/ktlint`, pinned by SHA-256 and kept in sync with `gradle/libs.versions.toml`. Zed and the pre-commit hook use this binary directly.
- pre-commit 4.7.0 at `/usr/local/bin/pre-commit`, using the zero-dependency zipapp pinned by SHA-256. It installs and runs the Git hook.
- `ANDROID_HOME` and `ANDROID_SDK_ROOT` both set to `/opt/android-sdk`.
- A non-root user `developer` (UID 1000, renamed from the base image's `ubuntu` user). Runtimes that implement `updateRemoteUserUID` remap the UID to the host user automatically.
- A persistent Gradle cache via the named volume `papertrail-gradle-cache` (mounted at the user's `~/.gradle` by `devcontainer.json`). The image pre-creates `/home/developer/.gradle` with developer ownership so Docker initializes new volumes with the correct owner. A volume created before that fix starts root-owned, and the wrapper then fails with `Could not create parent directory for lock file ...`; repair such a volume once with `docker exec -u root <container> chown -R developer:developer /home/developer/.gradle`.

The configuration does **not**:

- install the emulator or AVD system images;
- pass through USB devices or run the container as privileged;
- mount the container runtime's control socket into the container;
- install or substitute a Gradle version (builds go through the checked-in wrapper at `gradlew`);
- start a second adb server when the host server is unreachable;
- expose adb to all network interfaces; or
- require a particular editor or debugger.

### Host adb bridge

The container has no adb server of its own. Its adb **client** reaches the single host adb server over TCP:

1. On the host, the adb server listens on `127.0.0.1:5037` as usual.
2. `scripts/host-adb-bridge.sh` (run on the **host**) starts `socat` forwarders that bind each local Docker bridge gateway address (for example `172.17.0.1:5037`) and forward to `127.0.0.1:5037`. Only Docker bridge interfaces are bound — adb is never exposed on the LAN or other host interfaces.
3. In the container, `host.docker.internal` resolves to the container network's gateway (`runArgs: --add-host=host.docker.internal:host-gateway`), and `ADB_SERVER_SOCKET=tcp:host.docker.internal:5037` (set via `containerEnv`) points the adb client at the forwarder.

Usage — run on the host, after the container has been started at least once (Docker brings a bridge interface up only when the first container attaches to it):

```bash
adb start-server               # host adb server (sole device authority)
scripts/host-adb-bridge.sh     # start forwarders; idempotent, safe to re-run
scripts/host-adb-bridge.sh --status
scripts/host-adb-bridge.sh --stop
```

The `adb` on the container's `PATH` is a wrapper (`.devcontainer/adb`) that enforces the contract:

- `adb start-server` / `adb kill-server` are refused with a message to run them on the host — the container can never start or kill a server.
- If the host server is unreachable through the bridge, every adb command fails with an actionable host-setup message instead of starting a second server.
- Otherwise it execs the real client, which talks to the host server.

If the host-adb connection is unavailable, the fallback is to run adb on the host against the shared project workspace.

> **Version alignment:** the image's platform-tools currently match the host's (37.0.3). If the host adb is upgraded, rebuild the image so client and server versions stay compatible.

### Opening and rebuilding the container

1. Open the repository with an editor that supports the Dev Containers specification.
2. Use that editor's command to reopen the project in the container.
3. On the host, start the adb server and the bridge forwarders before using container-side adb commands:

   ```bash
   adb start-server
   scripts/host-adb-bridge.sh
   ```

Rebuild behavior varies by editor. After changing the devcontainer configuration, manually rebuild/recreate the container if the editor does not do so automatically.

Editor-specific notes:

- **Zed:** does not honor the `remoteUser` property (the image's default user `developer`, UID 1000, applies instead — matching typical Linux hosts) and does not rebuild automatically when `devcontainer.json` changes; restart the container manually. Zed may ask for confirmation before applying `runArgs`/`mounts` from a project's devcontainer configuration.
- Runtimes that implement `updateRemoteUserUID` (for example the Dev Containers CLI and VS Code on Linux) remap the container user's UID to the host user, so files created in the shared workspace keep host ownership.

## Daily build and test workflow

The steps below are **ordered**: the host-adb bridge forwarders can only bind once the devcontainer has started, because Docker brings a bridge interface up only when the first container attaches to it.

### 1. On the host: adb server and device

```bash
adb start-server
adb devices -l

# For the emulator (see section 4 for the Wayland/Qt note):
android emulator start papertrail-api33
```

For hardware, plug in the device instead of starting the emulator. When both are connected, select the target explicitly with `adb -s SERIAL` or `ANDROID_SERIAL`.

### 2. Start the devcontainer

Open (or reopen) the project in the container with your editor's Dev Containers command.

### 3. On the host: start the adb bridge forwarders

```bash
scripts/host-adb-bridge.sh
```

Run this **only after step 2**. Before the container has started, the bridge addresses are not up yet and the script warns and skips them — re-run it afterwards (it is idempotent).

### 4. In the devcontainer: build, install, debug

```bash
adb devices -l
```

Build the debug APK:

```bash
./gradlew assembleDebug
```

> **No `local.properties`:** the workspace is shared between host and container, so a machine-specific `local.properties` (written by Android Studio or `android create`) cannot hold a valid `sdk.dir` for both. Builds resolve the SDK from `ANDROID_HOME`/`ANDROID_SDK_ROOT` in each plane (host: the SDK from step 2; container: `/opt/android-sdk`). If the file exists, delete it — a stale `sdk.dir` makes container builds warn or fail. Local (non-container) builds additionally need the module's compile platform and build tools in the host SDK, for example `sdkmanager --install "platforms;android-36" "build-tools;36.0.0"`.

Debug builds sign with the checked-in `app/debug.keystore` (ADR-0026), so APKs built on any plane are update-compatible and `adb install -r` works across host and container.

Zed users: `.zed/tasks.json` defines project tasks for the container-side steps above (task spinner: `adb: list devices`, `adb: logcat`, `adb: shell`, `adb: screenshot`, `build: assembleDebug`, `install: app-debug.apk`, `run: launch Papertrail`), and `.zed/settings.json` pins the integrated terminal shell to bash, which is what the devcontainer image provides. The Kotlin extension (zed-extensions/kotlin) must be installed manually from Zed's extension gallery (`auto_install_extensions` is not allowed in project config); `.zed/settings.json` selects JetBrains' official kotlin-lsp (which imports the Gradle build from the repository root) and disables the community kotlin-language-server, which cannot resolve Android/Gradle classpaths. The extension downloads the language server inside the container on first use. Kotlin formatting on save uses the devcontainer's ktlint CLI rather than the language server (see step 5). The tasks assume a single attached device; with several, run adb manually with `-s SERIAL`.

Contributors building locally can run the same wrapper command with their local JDK and Android build SDK (compile platform and build tools installed, and `ANDROID_HOME` set per step 2). Steps 2–3 are devcontainer-only; local builds skip them and run adb directly on the host.

### 5. Kotlin lint, formatting, and pre-commit

Run the style check or apply the formatter from the repository root:

```bash
./gradlew ktlintCheck
./gradlew ktlintFormat
```

These tasks use the ktlint version pinned in `gradle/libs.versions.toml`; a separate CLI installation is not required. `.editorconfig` defines the shared style (two-space indentation, 100-column limit, Android Studio rules with the standard Compose function-naming exception).

Install the Git pre-commit check once after cloning on the host or in an existing devcontainer:

```bash
pre-commit install --overwrite
```

New devcontainers do this automatically. The hook runs `ktlint` directly on staged `.kt` and `.kts` files. It does not format them: run `./gradlew ktlintFormat`, review the result, and stage it before committing.

Zed's Kotlin settings also call `ktlint` directly and enable format-on-save. The devcontainer provides the pinned binary, so rebuild/recreate the container after changing the Dockerfile. Outside the devcontainer, install ktlint 2.0.0 and pre-commit 4.7.0 on `PATH` to use the same hook and Zed settings.

### Install and debug with adb

The debug APK path for the current module configuration:

```text
app/build/outputs/apk/debug/app-debug.apk
```

From the repository root, either in the container with a working host-adb bridge or directly on the host:

```bash
adb devices -l
adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s SERIAL logcat
```

Replace `SERIAL` with the emulator or device serial from `adb devices -l`. Useful adb-only debugging commands include:

```bash
adb -s SERIAL shell
adb -s SERIAL logcat -v threadtime
adb -s SERIAL uninstall PACKAGE_NAME
adb -s SERIAL exec-out screencap -p > screen.png
```

The baseline workflow is editing/building with the contributor's chosen tools and using adb for installation, logs, screenshots, and device inspection. Integrated breakpoints are editor-dependent and are not included.

The Android CLI offers optional conveniences on top of adb — `android install` (incremental APK installation), `android run` (deploy and launch), `android screen capture` (PNG screenshots), and `android layout` (UI hierarchy as JSON); see the `android-cli` skill. These do not replace the host-adb authority model above.

## Troubleshooting

| Symptom | What to check manually |
|---|---|
| No devices in the container | Run `adb devices` on the host first. Then check the host adb server is running and the forwarders are up: `scripts/host-adb-bridge.sh --status`. Do not start a second container server. |
| `adb: cannot reach the host adb server at host.docker.internal:5037` | On the host, run `adb start-server` and `scripts/host-adb-bridge.sh`. If the script warns that a bridge address is not up, start the devcontainer first (Docker brings bridge interfaces up with the first attached container) and re-run the script. |
| Container user or file ownership looks wrong (for example in Zed) | Zed does not honor `remoteUser`; the image default user `developer` (UID 1000) applies. On hosts where the user is not UID 1000, prefer a runtime with `updateRemoteUserUID` support or adjust ownership of workspace files. |
| adb client/server version mismatch | Align the container platform-tools client with the host, or run adb directly on the host. Restart only the host server after aligning versions. |
| `unauthorized` | Accept the device prompt; revoke old USB debugging authorizations if necessary. |
| `offline` | On the host, run `adb kill-server`, reconnect USB or restart the emulator, then run `adb start-server`. |
| Physical device not listed | Check USB debugging, cable/port, operating-system device permissions, and host `adb devices` without the container. |
| Emulator reports no acceleration | Run `emulator -accel-check` and follow the platform-specific acceleration guide. |
| Emulator fails to start with a Qt platform plugin error | Wayland session and the emulator's bundled Qt lacks the `wayland` plugin; start with `QT_QPA_PLATFORM=xcb` (XWayland) or `--headless` (section 4). |
| `avdmanager`: "Package path is not valid" / "Valid system image paths are: null" | `avdmanager` derives the SDK root from its own binary location and ignores `ANDROID_HOME`; ensure cmdline-tools physically lives in `$ANDROID_HOME/cmdline-tools/latest` (step 2), the image is installed in that SDK (step 3), and the package path uses the semicolon format. |
| `android sdk` commands crash with `AccessDeniedException` | The SDK directory is not user-writable (the CLI locks a file inside it). Move `ANDROID_HOME`/`ANDROID_SDK_ROOT` to a user-writable location. |
| Gradle cannot find the SDK | Confirm that `ANDROID_HOME`/`ANDROID_SDK_ROOT` are correct and install the module's requested compile SDK in the build environment. |
| `gradlew` is missing | The Gradle wrapper files were not checked out; restore them from the repository. |
| Container changes do not appear | Manually rebuild/recreate and reopen the devcontainer if the editor did not do so automatically (Zed never does this automatically). |

## Project constraints to preserve

- Native Kotlin/Jetpack Compose per ADR-0004.
- No Google Play Services or proprietary Google libraries per ADR-0005.
- Minimum SDK API 29 (ADR-0008); target SDK 35, matching the Boox Go 10.3's Android 15 runtime (ADR-0027); emulator runtime API 33.
- Use an AOSP emulator image without Play Services.
- Keep `local.properties`, SDK paths, AVD data, adb keys, release signing material, and `poc/.papertrail.json` out of git. Exception: the debug keystore `app/debug.keystore` is intentionally committed (ADR-0026) — debug builds only, never release signing.
- Keep debug logs anonymized: no tokens, personal data, article content, or device identifiers per ADR-0006.

## References

- [Dev Containers specification](https://containers.dev/)
- [Dev Container configuration reference](https://containers.dev/implementors/json_reference/)
- [Android sdkmanager](https://developer.android.com/tools/sdkmanager) (deprecated, still used in this guide)
- [Android CLI (the replacement for sdkmanager)](https://developer.android.com/tools/agents/android-cli)
- [android-cli agent skill](https://github.com/android/skills/tree/main/devtools/android-cli) (installed project-local at `.agents/skills/android-cli/`)
- [Android adb](https://developer.android.com/tools/adb)
- [Android emulator acceleration](https://developer.android.com/studio/run/emulator-acceleration)
- [Managing AVDs](https://developer.android.com/studio/run/managing-avds)
- Project ADRs: [index](docs/adr/README.md), [ADR-0004](docs/adr/0004-native-android-kotlin-compose.md), [ADR-0005](docs/adr/0005-no-google-play-services.md), [ADR-0008](docs/adr/0008-minimum-sdk-android-compat.md)
