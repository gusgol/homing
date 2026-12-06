# Continuous integration

GitHub Actions runs [`CI`](../.github/workflows/ci.yml) on pull requests and pushes to `main`.
The workflow grants read-only repository contents access and cancels superseded runs for the
same Git ref. All three jobs run on Ubuntu. Action references are pinned to commit SHAs.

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
Firebase deployment is manual. Release signing and release builds are tracked in
[issue #14](https://github.com/gusgol/homing/issues/14).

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
