# Continuous integration

GitHub Actions runs [`CI`](../.github/workflows/ci.yml) on pull requests. The Firebase dev release
workflow also calls it for each push to `main`. Pull request checks cancel superseded runs for
the same Git ref. All three jobs run on Ubuntu with read-only repository contents access.
Action references are pinned to commit SHAs.

| Job | Runtime | Checks |
| --- | --- | --- |
| `check` · Format, test, Android build | Temurin JDK 17, Gradle wrapper | Spotless/ktlint, module dependency rules, JVM-hosted tests in `:core` and `:data:firebase` (including architecture tests), Android Lint and the `DevDebug` build. |
| `security-rules` · Security Rules and deletion tests | Temurin JDK 21, Node.js 24 | Firestore and Storage Security Rules tests first. Then builds Functions and runs deletion, authorization, data-isolation and project extraction quota checks with Auth, Firestore, Storage and Functions emulators. |
| `functions` · Cloud Functions tests | Node.js 22 | Installs locked dependencies, compiles TypeScript and runs the Functions unit suite with local fixtures and test servers. |

The Android job generates a placeholder Firebase config for `demo-homing`. Both emulator suites
explicitly select `demo-homing`, and the Functions unit job uses synthetic data. The workflow
requires no Firebase credentials, Vertex credentials or release signing secrets.

Current CI covers Android debug compilation and host tests. The README has separate instructions
for [iOS simulator tests](../README.md#test-and-check) and [Android instrumentation](../README.md#firebase-emulator-suite).

## Firebase dev releases

Each push to `main` queues a [Firebase dev release](../.github/workflows/firebase-dev.yml).
After all three checks pass, the release job fetches the Android dev Firebase config, builds a
signed `DevRelease` APK, deploys Cloud Functions to `gusgol-homing-dev` and distributes the APK
to the `testers` group. Deployments run one at a time. The workflow reports a failed deployment
or upload in GitHub Actions. Functions deployment must succeed before the upload begins.
Firestore and Storage rules are deployed separately. The release job leaves AI extraction at the
value in `functions/.env`.

The APK uses package `com.gusgol.homing.dev` and version code `1000 + github.run_number`.
Re-running the same workflow run keeps its version code. Preserve the signing key so testers
can install updates. For the one-time setup, see [owner setup](owner-setup.md#android-app-distribution-and-functions-ci).
Store release and iOS signing are tracked in [issue #14](https://github.com/gusgol/homing/issues/14).

## Run the checks locally

Run the commands below from the repository root. To build Android in a clean checkout, use the
[README setup](../README.md#local-configuration) or generate the same demo configuration used in
CI with `./scripts/ci/write-placeholder-firebase-config.sh`. That script preserves an existing
config file.

**Android and shared code** · Use JDK 17 and the Android SDK.

```sh
./gradlew spotlessCheck checkModuleDependencies
./gradlew :core:testAndroidHostTest :data:firebase:testAndroidHostTest
./gradlew :androidApp:lintDevDebug :androidApp:assembleDevDebug
```

**Functions unit tests** · Use Node.js 22, the deployed runtime version.

```sh
npm --prefix functions ci
npm --prefix functions test
```

**Security Rules, deletion and quota** · Use JDK 21 and Node.js 24 to match the CI job. Run
these emulator suites one at a time because they share ports. Keep `AI_EXTRACTION=off`.

```sh
npm --prefix firebase/tests ci
npm --prefix firebase/tests run test:emulator
npm --prefix functions ci
npm --prefix functions run build
./firebase/tests/node_modules/.bin/firebase emulators:exec --project demo-homing \
  --only auth,firestore,storage,functions 'node functions/test/deletion.emulator.mjs'
```

The Rules test script starts Firestore and Storage using the CLI version locked by
`firebase/tests/package-lock.json`. The second suite uses that same CLI and requires the compiled
Functions entry point. See [Cloud Functions](firebase-functions.md) for the handlers and
[the operations runbook](operations.md) for rollout and recovery.
