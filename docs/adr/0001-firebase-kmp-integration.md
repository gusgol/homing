# ADR 0001 — Firebase integration for the KMP app

- **Status:** Accepted
- **Date:** 2026-12-03
- **Issue:** #2

## Context

Homing uses Firebase (Auth, Firestore, Storage, later Cloud Functions and App Check) from a Kotlin Multiplatform app for Android and iOS. There is no official Google Kotlin Multiplatform Firebase SDK. Shared code must not depend on Firebase SDK types (AGENTS.md §4–§5).

Options evaluated (December 2026):

| Option | Notes |
|---|---|
| **GitLive `firebase-kotlin-sdk` 2.8.0** (stable, 2026-11-05) | Community-maintained, actively released. Covers Auth, Firestore, Storage, Functions, Messaging, Remote Config, Crashlytics, Perf, Database, Installations, Analytics. Built with Kotlin 2.2.21, Firebase Android BoM 34.18.0, Firebase iOS SDK 12.19. **No App Check module.** iOS apps must link `firebase-ios-sdk` themselves. |
| GitLive 3.0.0-rc1 (2026-11-30) | Pre-release. Publishes SwiftPM dependency metadata so Kotlin's SwiftPM import can link Firebase automatically. Rejected for now: not stable. |
| Native SDKs behind our own interfaces | No third-party SDK, but roughly twice the adapter code (Kotlin for Android plus Swift bridges for iOS). Kept as the fallback for gaps. |

## Decision

1. **SDK:** GitLive 2.8.0 for Auth, Firestore, and Storage, used only inside `:data:firebase`.
2. **iOS linking:** the Xcode project adds `firebase-ios-sdk` through Swift Package Manager (≥ 13.2.0, up to next major; `Package.resolved` is committed). GitLive requires 12.19.3 or ≥ 13.1.1 because of the eMudhra CA issue in older Firestore SDKs. Products linked: FirebaseCore, FirebaseAuth, FirebaseFirestore, FirebaseStorage.
3. **Module boundary:**
   - `:core` — domain interfaces (e.g. `BackendHealthCheck`), design system, navigation, features. No Firebase.
   - `:data:firebase` — GitLive-based implementations. Public API exposes only domain types and plain Kotlin (`firebaseBackendHealthCheck(): BackendHealthCheck`, `FirebaseBackend.useEmulators(host)`); implementation classes taking SDK types are `internal`.
   - `:shared` — composition root and iOS `Shared` framework.
   The split exists because GitLive's iOS klibs always tell the linker to link the Firebase frameworks. Xcode provides them through SPM, but Gradle's standalone iOS test executables cannot, so any module depending on GitLive cannot run Kotlin/Native tests. Keeping Firebase out of `:core` keeps all domain/UI tests running on both the JVM and the iOS simulator.
4. **Initialization:** Android creates the default app via the Google Services Gradle plugin; iOS calls `FirebaseApp.configure()` in `iOSApp.init`. Both then call shared `initializeBackend(firebaseEmulatorHost)`.
5. **Environments:**
   - `local` — Firebase Emulator Suite (Auth 9099, Firestore 8080, Storage 9199, UI 4000; see `firebase.json`).
   - `dev` — Firebase project `gusgol-homing-dev`. Android flavor `dev` (`com.gusgol.homing.dev`), iOS `Debug` configuration (`com.gusgol.homing.dev`).
   - `prod` — not created yet. Android flavor `prod` and iOS `Release` (`com.gusgol.homing`) are wired to expect a prod config file; creating the project is deferred to release work (#14).
   - Client config files (`google-services.json`, `GoogleService-Info.plist`) are gitignored and downloaded with the Firebase CLI (README).
6. **Security Rules:** baseline deny-all for Firestore and Storage, plus a narrowly scoped `_health/{uid}` probe document used by the smoke test. Feature issues add rules with emulator tests.

## Shared vs native vs backend

| Capability | Where |
|---|---|
| Auth (anonymous, email/password, OAuth credentials) | Shared via GitLive |
| Firestore reads/writes/listeners | Shared via GitLive |
| Storage uploads/downloads | Shared via GitLive |
| Emulator wiring | Shared via GitLive (`useEmulator`) |
| App Check | **Native adapter required** (not in GitLive): Play Integrity on Android, App Attest/DeviceCheck on iOS; add when App Check is enabled |
| Platform sign-in UIs (Google/Apple) | Native: platform obtains the credential, shared code signs in with it (decided in #3) |
| Privileged operations, extraction, AI calls | Backend (Cloud Functions), never in the client |

## Consequences

- Shared Firebase code is written once, in `:data:firebase`, with coroutine/serialization APIs.
- Kotlin/Native tests for `:data:firebase` don't run. Its behavior is covered by Android host tests (when added) and the instrumented emulator smoke test (`FirebaseEmulatorSmokeTest`). iOS is verified by building the app and running it against the emulators (README).
- Revisit when GitLive 3.0 is stable and Kotlin's SwiftPM import leaves alpha: that would let `:data:firebase` run iOS tests and remove the manual SPM step.
- GitLive is community-maintained. If it stalls, the domain interfaces let us swap in native adapters module by module.
