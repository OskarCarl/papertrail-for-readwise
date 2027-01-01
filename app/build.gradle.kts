import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.aboutlibraries.android)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
  alias(libs.plugins.ktlint)
}

val versionProperties = Properties().apply {
  rootDir.resolve("version.properties").inputStream().use(::load)
}
val versionMajor = versionProperties.getProperty("major")?.toIntOrNull()
  ?: error("version.properties must define an integer major")
val versionMinor = versionProperties.getProperty("minor")?.toIntOrNull()
  ?: error("version.properties must define an integer minor")
val versionPatch = versionProperties.getProperty("patch")?.toIntOrNull()
  ?: error("version.properties must define an integer patch")
require(versionMajor >= 0) { "Version major must not be negative" }
require(versionMinor in 0..999) { "Version minor must be between 0 and 999" }
require(versionPatch in 0..999) { "Version patch must be between 0 and 999" }

val appVersionName = "$versionMajor.$versionMinor.$versionPatch"
val appVersionCode = versionMajor * 1_000_000L + versionMinor * 1_000L + versionPatch
require(appVersionCode in 1..2_100_000_000L) {
  "Derived versionCode must be between 1 and 2100000000"
}

val gitCommit = try {
  providers.exec {
    workingDir(rootDir)
    commandLine("git", "rev-parse", "--short=7", "HEAD")
    isIgnoreExitValue = true
  }.standardOutput.asText.get().trim().ifBlank { "unknown" }
} catch (_: Exception) {
  "unknown"
}

ktlint {
  version.set(libs.versions.ktlint.get())
}

aboutLibraries {
  offlineMode = true
  collect {
    configPath = file("aboutlibraries")
    includePlatform = false
    fetchRemoteLicense = false
    fetchRemoteFunding = false
  }
}

android {
  namespace = "app.papertrail.reader"
  compileSdk = 36
  defaultConfig {
    applicationId = "app.papertrail.reader"
    minSdk = 29
    targetSdk = 35
    versionCode = appVersionCode.toInt()
    versionName = appVersionName
  }

  signingConfigs {
    // Checked-in debug keystore (ADR-0026) with the well-known Android debug
    // credentials. Debug builds only — never use this key for release signing.
    // Keeps APKs from every plane (host, devcontainer, CI) signature-compatible
    // so `adb install -r` works when switching build planes.
    getByName("debug") {
      storeFile = file("debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    debug {
      signingConfig = signingConfigs.getByName("debug")
      versionNameSuffix = "-debug-$gitCommit"
    }
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }

  sourceSets {
    // Shared by debug fixtures/previews and local tests, never packaged in release.
    getByName("debug") {
      kotlin.directories.add("src/testFixtures/kotlin")
      resources.directories.add("src/testFixtures/resources")
    }
    getByName("test") {
      kotlin.directories.add("src/testFixtures/kotlin")
      resources.directories.add("src/testFixtures/resources")
    }
  }

  testOptions {
    unitTests.isIncludeAndroidResources = true
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.aboutlibraries.core)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.activity.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)

  // Navigation 3 (ADR-0030)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)

  // OAuth login (ADR-0003, ADR-0029): Custom Tabs + Ktor + kotlinx.serialization (ADR-0030)
  implementation(libs.androidx.browser)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.ktor.client.android)
  implementation(libs.ktor.client.content.negotiation)
  implementation(libs.ktor.serialization.kotlinx.json)
  implementation(libs.kotlinx.serialization.json)
  // Native article HTML parsing; no WebView or JavaScript (ADR-0024).
  implementation(libs.ksoup)

  // Image loading for Reader View (ADR-0021, ADR-0023, ADR-0024).
  // Coil disk cache is disabled per ADR-0021; this store owns persistence.
  // No coil-network artifact: downloads go through ReaderImageStore's own ktor client.
  implementation(libs.coil.compose)
  implementation(libs.coil.svg)

  // Room local caching and bounded, metadata-only lists (ADR-0010, ADR-0032)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.paging)
  implementation(libs.androidx.paging.runtime)
  implementation(libs.androidx.paging.compose)
  ksp(libs.androidx.room.compiler)

  // Unit tests
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.androidx.paging.testing)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}
