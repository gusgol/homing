# Homing

Homing helps a household collect property listings from portals, agency sites, social media, and messages, organize them into shared Searches, and evaluate them together. Android and iOS, built with Kotlin Multiplatform and Compose Multiplatform.

Contributors and coding agents: read [AGENTS.md](./AGENTS.md) first. It is the canonical engineering playbook.

## Project layout

| Path | What lives there |
|---|---|
| `shared/` | KMP library: shared Compose UI, navigation, theme, features. `commonMain`, `iosMain`, `commonTest` |
| `androidApp/` | Thin Android entry point (`MainActivity`) |
| `iosApp/` | Thin iOS entry point (SwiftUI shell hosting the shared UI) and Xcode project |
| `gradle/libs.versions.toml` | Every dependency and plugin version |

Inside `shared/src/commonMain/kotlin/com/gusgol/homing/` code is grouped by feature (`feature/…`), shared building blocks (`core/…`), and the navigation shell (`navigation/`).

## Prerequisites

- **JDK 17 or newer** on `PATH` / `JAVA_HOME`.
- **Android SDK** with an API 37 platform. Android Studio installs it; AGP downloads the exact `compileSdk` platform (37.2) on first build if licenses are accepted.
- **Xcode 27+** with an iOS simulator runtime (macOS only; needed for iOS builds).
- No global Gradle install: use the included `./gradlew` wrapper.

## Local configuration

- `local.properties` (gitignored) must point to your Android SDK if `ANDROID_HOME` is not set:
  ```
  sdk.dir=/Users/<you>/Library/Android/sdk
  ```
  Android Studio creates it automatically.
- Secrets and per-environment files (`google-services.json`, `GoogleService-Info.plist`, keystores, `.env`) are gitignored and must never be committed. Firebase setup arrives with issue #2.

## Build and run

Android:

```bash
./gradlew :androidApp:assembleDebug
```

```bash
./gradlew :androidApp:installDebug
```

iOS: open `iosApp/iosApp.xcodeproj` in Xcode, pick a simulator, and Run. Xcode's "Compile Kotlin Framework" build phase calls Gradle to build the `Shared` framework. From the command line:

```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'platform=iOS Simulator,name=iPhone 18 Pro' CODE_SIGNING_ALLOWED=NO build
```

(Replace the simulator name with one listed by `xcrun simctl list devices available`.)

## Test and check

Common tests on the JVM (fast, runs in CI):

```bash
./gradlew :shared:testAndroidHostTest
```

Common tests on the iOS simulator (macOS only):

```bash
./gradlew :shared:iosSimulatorArm64Test
```

Formatting and lint (ktlint via Spotless, Android Lint):

```bash
./gradlew spotlessCheck :androidApp:lintDebug
```

Auto-fix formatting:

```bash
./gradlew spotlessApply
```

CI (`.github/workflows/ci.yml`) runs formatting, common tests, Android Lint, and the Android debug build on every push and pull request.

## Localization

The default locale is Brazilian Portuguese (pt-BR): `shared/src/commonMain/composeResources/values/strings.xml`. English lives in `values-en/`. All user-facing text goes through string resources.
