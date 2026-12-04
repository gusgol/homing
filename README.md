# Homing

Homing helps a household collect property listings from portals, agency sites, social media, and messages, organize them into shared Searches, and evaluate them together. Android and iOS, built with Kotlin Multiplatform and Compose Multiplatform, backed by Firebase.

Contributors and coding agents: read [AGENTS.md](./AGENTS.md) first. It is the canonical engineering playbook. Architecture decisions live in [docs/adr](./docs/adr).

## Project layout

| Path | What lives there |
|---|---|
| `core/` (`:core`) | Firebase-free shared code: domain interfaces, navigation, features, string resources. Tests run on the JVM and the iOS simulator |
| `core/designsystem/` (`:core:designsystem`) | `HomingTheme`: colors, typography, shapes, fonts, tokens. Spec: [docs/design/design-system.md](./docs/design/design-system.md) |
| `data/firebase/` (`:data:firebase`) | Firebase adapters (GitLive SDK) implementing `:core` interfaces. See [ADR 0001](./docs/adr/0001-firebase-kmp-integration.md) |
| `shared/` (`:shared`) | Composition root; exports the iOS `Shared` framework |
| `androidApp/` | Thin Android entry point. Flavors `dev` / `prod` |
| `iosApp/` | Thin SwiftUI entry point and Xcode project. Configs `Debug` (dev) / `Release` (prod) |
| `firebase/`, `firebase.json` | Security Rules, indexes, Emulator Suite config |
| `gradle/libs.versions.toml` | Every dependency and plugin version |

## Prerequisites

- **JDK 17 or newer** on `PATH` / `JAVA_HOME`.
- **Android SDK** with an API 37 platform. AGP downloads the exact `compileSdk` platform (37.2) on first build if licenses are accepted.
- **Xcode 27+** with an iOS simulator runtime (macOS only). Xcode resolves `firebase-ios-sdk` through Swift Package Manager on first build.
- **Firebase CLI** (`npm install -g firebase-tools`) and Node.js, for config download and the Emulator Suite.
- No global Gradle install: use `./gradlew`.

## Local configuration

Steps that need the owner's accounts, billing or keys (Blaze, Storage, Functions deploy, AI, Maps key, Apple team, stores) are listed in [docs/owner-setup.md](docs/owner-setup.md).

These files are gitignored and must never be committed.

1. **Android SDK path** (only if `ANDROID_HOME` is unset): `local.properties` with `sdk.dir=/path/to/Android/sdk`. Android Studio creates it.
2. **Firebase client config for dev** (project `gusgol-homing-dev`). Sign in, list the app IDs, and download:

   ```bash
   firebase login
   ```

   ```bash
   firebase apps:list --project gusgol-homing-dev
   ```

   ```bash
   firebase apps:sdkconfig ANDROID <android-app-id> --project gusgol-homing-dev -o androidApp/src/dev/google-services.json
   ```

   ```bash
   firebase apps:sdkconfig IOS <ios-app-id> --project gusgol-homing-dev -o iosApp/Config/dev/GoogleService-Info.plist
   ```

   The Xcode build fails with a clear message if the iOS file is missing. Prod (`androidApp/src/prod/`, `iosApp/Config/prod/`) is not set up yet; Android `prod` variants appear automatically once `androidApp/src/prod/google-services.json` exists.

## Build and run

Android (dev):

```bash
./gradlew :androidApp:installDevDebug
```

iOS: open `iosApp/iosApp.xcodeproj`, pick a simulator, and Run (the `Debug` configuration uses dev). From the command line:

```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'platform=iOS Simulator,name=iPhone 18 Pro' CODE_SIGN_IDENTITY=- build
```

Keep simulator signing enabled (don't pass `CODE_SIGNING_ALLOWED=NO`): Firebase Auth stores the session in the keychain, which fails in an unsigned app.

## Firebase Emulator Suite

Start Auth, Firestore, and Storage locally (UI at http://localhost:4000):

```bash
firebase emulators:start --only auth,firestore,storage
```

Point an app at the emulators:

- Android: add `-Phoming.firebase.emulator=true` to the Gradle command (the app uses `10.0.2.2` from the emulator).
- iOS: build with `HOMING_FIREBASE_EMULATOR_HOST=127.0.0.1` (add it to the `xcodebuild` command, or set the build setting in Xcode).

In emulator mode, accounts you create exist only in the Auth emulator (see them at http://localhost:4000/auth), and password reset emails are listed there instead of being sent.

Emulator-backed end-to-end test (needs a running Android emulator or device): signs up, bootstraps the `users/{uid}` profile twice (idempotent, through the real Security Rules), signs out, and signs back in:

```bash
npm --prefix functions ci && npm --prefix functions run build
firebase emulators:exec --only auth,firestore,storage,functions "./gradlew :androidApp:connectedDevDebugAndroidTest"
```

It also captures a listing URL and checks that the extraction function fails cleanly (the URL is kept) and that facts can be entered by hand. It also captures a listing image: only members can read it, and with AI off the listing is kept for manual entry. Finally, it edits a listing (the edit is signed with `updatedBy`), deletes it, and waits for the backend to delete its image.

## Security Rules tests

Firestore and Storage rules (`firebase/firestore.rules`, `firebase/storage.rules`) are tested against the emulators with a `demo-` project, so no credentials are needed. Requires Node.js and Java 21. Runs in CI.

```bash
cd firebase/tests && npm ci && npm run test:emulator
```

## Cloud Functions

`functions/` (TypeScript, Node 22) holds the listing extraction trigger ([ADR 0005](docs/adr/0005-listings-and-url-extraction.md)) and the clean-up that runs when a listing is deleted ([ADR 0007](docs/adr/0007-listing-details-editing-and-deletion.md)). Unit tests use local HTTP servers and synthetic pages only, with no live network or AI:

```bash
cd functions && npm ci && npm test
```

`functions/.env` holds non-secret parameters. AI extraction is off by default (`AI_EXTRACTION=off`); set it to `vertex` to use Gemini on Vertex AI with the function's service identity (no API key). Deploying needs the Blaze plan:

```bash
firebase deploy --only functions --project gusgol-homing-dev
```

## Maps

A Search can be shown as a map ([ADR 0008](docs/adr/0008-search-map.md)):

- **iOS** uses MapKit and needs no key.
- **Android** uses Google Maps. Put a key in `local.properties` (gitignored), or pass it as a Gradle
  property or environment variable:

  ```properties
  MAPS_API_KEY=your-key
  ```

  Restrict the key in Google Cloud to *Maps SDK for Android* and to the app's package and signing SHA-1.
  Without a key the app still builds, and its map view says the map is unavailable.

## Sharing to Homing

Android: the app accepts shared text (`ACTION_SEND`, `text/plain`) and images (`image/*`), so "Share → Homing" works from any browser or messenger. iOS: the `HomingShare` share extension saves the shared link or image in the App Group `HOMING_APP_GROUP` (`group.com.gusgol.homing.dev` in Debug), and the app opens the capture screen when it becomes active. Running it on a device needs a signing team with that App Group registered; the simulator works without one.

## Image capture

Screenshots and photos are re-encoded to JPEG (max 2048 px) and stored at `searches/{searchId}/listings/{listingId}/source/original.jpg` ([ADR 0006](docs/adr/0006-image-capture-and-storage.md)). The real dev project needs Cloud Storage set up (Firebase console → Storage → Get started); then deploy its rules:

```bash
firebase deploy --only storage --project gusgol-homing-dev
```

## Authentication

Email and password, with password reset (decisions in [ADR 0002](docs/adr/0002-authentication-and-user-profile.md)). For the real dev project, enable the **Email/Password** provider in the Firebase console (Authentication → Sign-in method) and create the Firestore database; until then use the emulators.

## Test and check

Common tests on the JVM (fast, runs in CI):

```bash
./gradlew :core:testAndroidHostTest :data:firebase:testAndroidHostTest
```

All tests including the iOS simulator (macOS only):

```bash
./gradlew allTests
```

Compose UI tests (for example the Search list's loading, empty, populated, offline and error states) live in `core/src/iosTest` and run on the iOS simulator with `runComposeUiTest`, so they need no Android device:

```bash
./gradlew :core:iosSimulatorArm64Test
```

Architecture rules (module dependencies; package import rules run as `:core` tests). Both are explained in AGENTS.md §4:

```bash
./gradlew checkModuleDependencies :core:testAndroidHostTest
```

Formatting and lint (ktlint via Spotless, Android Lint):

```bash
./gradlew spotlessCheck :androidApp:lintDevDebug
```

Auto-fix formatting:

```bash
./gradlew spotlessApply
```

CI (`.github/workflows/ci.yml`) runs formatting, module dependency rules, JVM common tests (including architecture tests), Android Lint, and the Android dev build on every push to `main` and every pull request. It uses a placeholder Firebase config (`scripts/ci/write-placeholder-firebase-config.sh`), so it never talks to a real project.

## Localization

The default locale is Brazilian Portuguese (pt-BR): `core/src/commonMain/composeResources/values/strings.xml`. English lives in `values-en/`. All user-facing text goes through string resources.

## Operations

See the [operations runbook](docs/operations.md) for data deletion, retention, App Check, and emulator checks.
