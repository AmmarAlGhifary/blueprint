# Modules and compatibility

## Modules

`blueprint-core` is the engine and needs only Compose and kotlinx.serialization. `blueprint-defaults`
is the opt-in stock component pack and already includes `blueprint-core`. `blueprint-actions` is opt-in too;
it includes `blueprint-core` but not the stock pack.

All three are multiplatform: Android, desktop (JVM), `iosArm64` and `iosSimulatorArm64`. The
coordinates are the same everywhere, in `commonMain` too; Gradle module metadata picks the artifact for each
platform.

To try unreleased changes locally, run `./gradlew publishToMavenLocal` in this repository and add
`mavenLocal()` to your repositories.

## Requirements

From the build files (details in [CHANGELOG.md](../CHANGELOG.md)):

- Targets: Android, desktop (JVM), `iosArm64` and `iosSimulatorArm64`. There is no `iosX64`.
- Kotlin **2.3** or newer. The libraries are built with Kotlin 2.4.21 at `languageVersion`/`apiVersion`
  2.3, and their POMs depend on `kotlin-stdlib` 2.3.21. Every pull request compiles an Android consumer app
  against the freshly built libraries on Kotlin 2.3.21 and 2.4.21.
- Compose Multiplatform 1.11.1, which on Android is androidx Compose **1.11.2** or newer (BOM 2026.05.01,
  `material3` 1.4.0). The Android render tests also run against BOM 2026.06.01.
- Android: `minSdk` 23, `compileSdk` **35** or newer, Android Gradle Plugin 8.6 or newer. Android and
  desktop bytecode is Java 11.
- `blueprint-defaults` loads images with Coil **3.4.0**. If your app configures Coil, declare that version
  yourself; see the [0.4.0 notes](../CHANGELOG.md#040---2026-11-26).
- Kotlin only; the public API is pinned by `./gradlew apiCheck`.
