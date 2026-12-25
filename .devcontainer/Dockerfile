# syntax=docker/dockerfile:1
#
# Papertrail devcontainer image — Android BUILD plane only.
#
# Deliberately NOT included (see DEVELOPMENT.md, "Setup layout"):
# emulator, AVD system images, USB passthrough, privileged mode, and any
# container-local adb server. The emulator, AVDs, physical devices, and the
# sole adb server all live on the host; the container's adb client reaches
# that server through the host-adb bridge (scripts/host-adb-bridge.sh).

# Pinned JDK 17 (multi-arch manifest digest, eclipse-temurin:17-jdk-noble).
FROM eclipse-temurin:17-jdk-noble@sha256:e1023fefc4dc08fe5d48911edd23a43534c131cd06565857761a6485c59066c4

# Pinned Android command-line tools (classic sdkmanager/avdmanager layout).
# SHA-256 computed from the download whose SHA-1 matches the publisher's
# checksum in https://dl.google.com/android/repository/repository2-3.xml
# (commandlinetools-linux-17093898_latest.zip,
# sha1 004febf4fc1c08a429c3a8bb9811ce5b48c69652).
ARG CMDLINE_TOOLS_BUILD=17093898
ARG CMDLINE_TOOLS_SHA256=c71a5ad028f8cd0ed744b0876beb0007f93d082a7ba3e215685bb2b6420da9d3

ENV ANDROID_HOME=/opt/android-sdk \
    ANDROID_SDK_ROOT=/opt/android-sdk \
    PATH=/usr/local/bin:/opt/android-sdk/cmdline-tools/latest/bin:/opt/android-sdk/platform-tools:$PATH

RUN apt-get update \
 && apt-get install -y --no-install-recommends \
      ca-certificates \
      curl \
      git \
      procps \
      unzip \
 && rm -rf /var/lib/apt/lists/*

# Command-line tools must physically live at cmdline-tools/latest inside the
# SDK: avdmanager derives the SDK root from its own binary location.
RUN curl -fsSL -o /tmp/cmdline-tools.zip \
      "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_BUILD}_latest.zip" \
 && echo "${CMDLINE_TOOLS_SHA256}  /tmp/cmdline-tools.zip" | sha256sum -c - \
 && mkdir -p /tmp/cmdline-tools-unzip "${ANDROID_HOME}/cmdline-tools" \
 && unzip -q /tmp/cmdline-tools.zip -d /tmp/cmdline-tools-unzip \
 && mv /tmp/cmdline-tools-unzip/cmdline-tools "${ANDROID_HOME}/cmdline-tools/latest" \
 && rm -rf /tmp/cmdline-tools.zip /tmp/cmdline-tools-unzip

# Build-plane packages only, aligned with the app module's selected
# compileSdk 36 / AGP 9.0.1 (see android/app/build.gradle.kts); revisit when
# the module changes them. Platform-tools provides the adb CLIENT; the adb
# server stays on the host.
# Package paths use the semicolon format; current cmdline-tools display the
# slash format in listings but accept both.
RUN sdkmanager --install \
      "platforms;android-36" \
      "build-tools;36.0.0" \
      "platform-tools"

# Non-root user. The Ubuntu Noble base already ships user/group `ubuntu` with
# UID/GID 1000 (typical Linux host UID); rename it to `developer` and move its
# home. Dev Containers runtimes that implement updateRemoteUserUID remap the
# UID to the host user automatically. The image default user is set here (not
# only via remoteUser in devcontainer.json) because some editors (e.g. Zed) do
# not honor remoteUser.
RUN groupmod -n developer ubuntu \
 && usermod -l developer -d /home/developer -m ubuntu \
 && chown -R developer:developer "${ANDROID_HOME}"

# Pre-create the Gradle home with developer ownership. devcontainer.json mounts
# the named volume papertrail-gradle-cache over this path, and Docker
# initializes an empty named volume from the image directory (preserving
# ownership). Without this directory the volume starts root-owned and the
# Gradle wrapper fails with "Could not create parent directory for lock file".
# Volumes created before this fix need a one-time manual chown (see
# DEVELOPMENT.md, "Devcontainer configuration").
RUN mkdir -p /home/developer/.gradle \
 && chown -R developer:developer /home/developer/.gradle

# adb client wrapper: guarantees the container never starts its own adb server
# and fails with an actionable host-setup message when the host bridge is down.
COPY adb /usr/local/bin/adb
RUN chmod 0755 /usr/local/bin/adb

USER developer
WORKDIR /workspaces
