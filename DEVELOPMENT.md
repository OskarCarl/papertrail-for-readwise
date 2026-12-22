# Development

## Status and scope

Papertrail is still in the prototyping phase. The Android Gradle module has not been created yet.

This guide describes the selected hybrid setup: reproducible Android builds in a devcontainer, with the emulator, physical devices, and adb server managed on the host.

Contributors may use any operating system and editor. A devcontainer is optional: contributors who do not use one can install the same build tools locally. No editor-specific plugin is required by the project.

> **Current repository limitation:** there is no `.devcontainer/` configuration or `android/gradlew` yet. The devcontainer behavior below is a **planned automation contract**, not functionality that is already active. This document does not install software or change host configuration.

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
| JDK and Android build SDK | Optional when building locally | **Planned:** installed and pinned by the image |
| Gradle | Wrapper comes with the future Android module | **Planned:** builds use `android/gradlew`, never system Gradle |
| Emulator and system images | Manual installation and AVD creation | Deliberately not installed |
| Physical device/USB access | Manual device authorization | No USB passthrough |
| adb server | Manual start; sole device authority | **Planned:** client connects to the host server |
| APK installation and logcat | Always available as a fallback | **Planned:** available through the host-adb bridge |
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
| Android platform-tools | Provides adb for the host server and physical devices |
| Android emulator | Runs AVDs on the host |
| Hardware virtualization support | Required for practical emulator performance |
| Editor with Dev Containers support | Optional; local builds are also supported |

Configure the operating system's USB permissions for Android devices and ensure the user can access the container runtime and hardware virtualization. Consult the emulator acceleration guide linked below for platform-specific checks.

Useful checks after installation:

```bash
command -v adb java emulator sdkmanager
docker info                 # or the equivalent for another runtime
adb version
emulator -accel-check
```

Do not run adb through the system administrator account. Doing so can create a separately owned adb server and cause authorization problems.

### 2. Install Android SDK command-line tools

1. Download the command-line tools for the host platform from the [official Android downloads page](https://developer.android.com/studio#command-line-tools-only).
2. Verify the download using the publisher's published checksum.
3. Choose a user-writable SDK location and set `ANDROID_HOME` and `ANDROID_SDK_ROOT` to it.
4. Extract the tools so `sdkmanager` is located at:

```text
$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager
```

5. Add the following directories to `PATH` using the host platform's convention:

```text
$ANDROID_HOME/cmdline-tools/latest/bin
$ANDROID_HOME/platform-tools
$ANDROID_HOME/emulator
```

Review and accept the SDK licenses interactively:

```bash
sdkmanager --licenses
```

### 3. Install host runtime packages

The host needs platform-tools, the emulator, and runtime system images. The compile SDK and build-tools are intended to be installed in the devcontainer instead.

List available images and choose one matching the host CPU architecture:

```bash
sdkmanager --list
```

Install the host tools:

```bash
sdkmanager "platform-tools" "emulator"
```

Install the API 33 AOSP image, replacing `<host-abi>` with the appropriate value from the package list, such as `x86_64` or `arm64-v8a`:

```bash
sdkmanager "system-images;android-33;default;<host-abi>"
```

The `default` image is the AOSP choice without Google Play Services. Do **not** substitute `google_apis_playstore`; Papertrail must be tested without GMS per ADR-0005.

Optionally install an API 29 image for minimum-SDK testing:

```bash
sdkmanager "system-images;android-29;default;<host-abi>"
```

If platform-tools are installed both by the operating system and the Android SDK, check which adb is selected with `command -v adb` and keep client/server versions compatible. There must be only one host adb server.

### 4. Create and start an AVD

List available device definitions and choose one:

```bash
avdmanager list device
```

Replace `<device-id>` and `<host-abi>` with values appropriate for the host, then create the AVD. The command intentionally has no force/overwrite option:

```bash
avdmanager create avd \
  --name papertrail-api33 \
  --package "system-images;android-33;default;<host-abi>" \
  --device "<device-id>"
```

Start it on the host:

```bash
emulator -accel-check
emulator -avd papertrail-api33
```

An optional `papertrail-api29` AVD can be created the same way using the API 29 image.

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

## Planned devcontainer automation

A future `.devcontainer/devcontainer.json` and Dockerfile should automate only the build/environment plane:

- A pinned JDK 17 image and pinned Android command-line tools.
- Initial build packages `platforms;android-37` and `build-tools;36.0.0`, aligned with the current AGP baseline. These must be revisited if the Android module selects a different AGP/compile SDK.
- SDK platform-tools for the **adb client**, with `ANDROID_HOME` and `ANDROID_SDK_ROOT` set consistently.
- The project workspace and persistent Gradle caches.
- Optional editor/language-tooling customizations where supported; these must not become project requirements.
- Gradle builds through the Android module's checked-in wrapper. The container must not install or substitute its own Gradle version.
- An adb client connection to the host server. The connection mechanism depends on the host platform and container runtime and must be documented with the eventual configuration.

The configuration should **not**:

- install the emulator or AVD system images;
- pass through USB devices or run the container as privileged;
- mount the container runtime's control socket into the container;
- start a second adb server when the host server is unreachable;
- expose adb to all network interfaces; or
- require a particular editor or debugger.

If the host-adb connection is unavailable, container adb commands should fail with a useful host-setup message. The fallback is to run adb on the host against the shared project workspace.

### Opening and rebuilding the container

Once the configuration exists:

1. Open the repository with an editor that supports the Dev Containers specification.
2. Use that editor's command to reopen the project in the container.
3. Start the host adb server before using container-side adb commands.

Rebuild behavior varies by editor. After changing the devcontainer configuration, manually rebuild/recreate the container if the editor does not do so automatically.

## Daily build and test workflow

### On the host

Start adb and either the emulator or the physical device:

```bash
adb start-server
adb devices -l

# For the emulator:
emulator -avd papertrail-api33
```

For hardware, plug in the device instead of starting the emulator. When both are connected, select the target explicitly with `adb -s SERIAL` or `ANDROID_SERIAL`.

### In the devcontainer

After the Android module and its wrapper have been added:

```bash
cd android
./gradlew assembleDebug
```

At present this step is blocked because `android/gradlew` does not exist. Creating the Android application module is separate from this tooling guide.

Contributors building locally can run the same wrapper command with their local JDK and Android build SDK.

### Install and debug with adb

The exact APK path depends on the future module configuration. A typical debug APK path will be:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

From the repository root, either in the container with a working host-adb bridge or directly on the host:

```bash
adb devices -l
adb -s SERIAL install -r android/app/build/outputs/apk/debug/app-debug.apk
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

## Troubleshooting

| Symptom | What to check manually |
|---|---|
| No devices in the container | Is the host adb server running? Is the planned host-adb bridge configured? Run `adb devices` on the host first. Do not start a second container server. |
| adb client/server version mismatch | Align the container platform-tools client with the host, or run adb directly on the host. Restart only the host server after aligning versions. |
| `unauthorized` | Accept the device prompt; revoke old USB debugging authorizations if necessary. |
| `offline` | On the host, run `adb kill-server`, reconnect USB or restart the emulator, then run `adb start-server`. |
| Physical device not listed | Check USB debugging, cable/port, operating-system device permissions, and host `adb devices` without the container. |
| Emulator reports no acceleration | Run `emulator -accel-check` and follow the platform-specific acceleration guide. |
| Gradle cannot find the SDK | Confirm that `ANDROID_HOME`/`ANDROID_SDK_ROOT` are correct and install the module's requested compile SDK in the build environment. |
| `android/gradlew` is missing | The Android module has not been created yet; this is expected in the current repository. |
| Container changes do not appear | Manually rebuild/recreate and reopen the devcontainer if the editor did not do so automatically. |

## Project constraints to preserve

- Native Kotlin/Jetpack Compose per ADR-0004.
- No Google Play Services or proprietary Google libraries per ADR-0005.
- Minimum SDK API 29; primary hardware/emulator runtime API 33 per ADR-0008.
- Use an AOSP emulator image without Play Services.
- Keep `local.properties`, SDK paths, AVD data, adb keys, signing material, and `poc/.papertrail.json` out of git.
- Keep debug logs anonymized: no tokens, personal data, article content, or device identifiers per ADR-0006.

## References

- [Dev Containers specification](https://containers.dev/)
- [Dev Container configuration reference](https://containers.dev/implementors/json_reference/)
- [Android sdkmanager](https://developer.android.com/tools/sdkmanager)
- [Android adb](https://developer.android.com/tools/adb)
- [Android emulator acceleration](https://developer.android.com/studio/run/emulator-acceleration)
- [Managing AVDs](https://developer.android.com/studio/run/managing-avds)
- Project ADRs: [index](docs/adr/README.md), [ADR-0004](docs/adr/0004-native-android-kotlin-compose.md), [ADR-0005](docs/adr/0005-no-google-play-services.md), [ADR-0008](docs/adr/0008-minimum-sdk-android-compat.md)
