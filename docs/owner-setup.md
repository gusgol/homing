# Owner setup: what only you can do

The code runs fully on the local Firebase emulators. To use it against the real `gusgol-homing-dev`
project (and later on devices and the stores), some steps need your accounts, billing, or credentials.
Agents can't do them. This file lists every step, in a sensible order, and is kept up to date as
issues land.

Each step says what it unlocks. Steps marked **(done)** are already finished.

---

## 1. Firebase project basics (done)

- `gusgol-homing-dev` exists, with Android and iOS apps registered.
- Email/password sign-in is enabled.
- Firestore exists, and its rules and indexes are deployed per issue.
- Client config files are local only, never committed (README, "Local configuration"):
  - `androidApp/src/dev/google-services.json`
  - `iosApp/Config/dev/GoogleService-Info.plist`

## 2. Upgrade `gusgol-homing-dev` to the Blaze plan

**Unlocks:**

- Cloud Functions: automatic reading of URLs and screenshots, and the clean-up after a listing is deleted.
- Cloud Storage (new projects may require Blaze).
- Geocoding later.

1. Go to Firebase console → `gusgol-homing-dev` → ⚙ → *Usage and billing* → *Modify plan* → **Blaze**.
2. Link a billing account.
3. Recommended: in Google Cloud → Billing → *Budgets & alerts*, create a budget (e.g. R$ 50/month) with
   alerts at 50/90/100 %. Functions are bounded per call (ADR 0005), but a budget is the real safety net.

## 3. Set up Cloud Storage and deploy its rules

**Unlocks:** screenshot/photo capture against dev (without it, uploads fail in dev).

1. Firebase console → *Storage* → **Get started**. Pick the default bucket, in a location close to
   `southamerica-east1`.
2. Deploy the rules from the repo root:

   ```bash
   firebase deploy --only storage --project gusgol-homing-dev
   ```

## 4. Deploy Cloud Functions

**Unlocks:**

- URL extraction (structured data, metadata, text).
- Deleting a listing also deletes its image, ratings and comments.

Needs step 2. See the [dev deployment reference](firebase-functions.md#dev-deployment).

```bash
npm --prefix functions ci && npm --prefix functions run build
```

```bash
firebase deploy --only functions --project gusgol-homing-dev
```

If the deploy asks to enable APIs (Cloud Functions, Cloud Build, Artifact Registry, Eventarc, Cloud Run),
answer yes.

### Android App Distribution and Functions CI

The [Firebase dev release workflow](ci.md#firebase-dev-releases) uses a Google Cloud service
account, `homing-firebase-ci@gusgol-homing-dev.iam.gserviceaccount.com`. Set up GitHub Workload
Identity Federation with the `homing-github` pool and `github` provider. Trust pushes to
`refs/heads/main` from repository ID `1482610195` only. Grant the federated principal Workload
Identity User on the CI account, the CI account Cloud Functions Admin and Firebase App
Distribution Admin on the dev project, and Service Account User on the Functions runtime and
Cloud Build accounts it needs. See [Google Cloud federation setup](https://docs.cloud.google.com/iam/docs/workload-identity-federation-with-deployment-pipelines)
and [Cloud Functions IAM roles](https://docs.cloud.google.com/functions/docs/reference/iam/roles).

Set the GitHub Actions secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD` and
`ANDROID_KEY_PASSWORD`, and the variable `ANDROID_KEY_ALIAS`. Keep the App Distribution
keystore outside Git and keep a backup. To enable the map in distributed builds, set the optional
`MAPS_API_KEY` secret and register the distribution certificate fingerprint (see step 6).
The job downloads the dev Android Firebase configuration
with its short-lived credentials. Manage recipients in the existing **Testers** group with alias
`testers`. See [Firebase App Distribution](https://firebase.google.com/docs/app-distribution/android/distribute-cli).

## 5. Optional: turn on AI extraction (Gemini on Vertex AI)

**Unlocks:**

- Reading screenshots and photos.
- AI help on pages without structured data.

Off by default (`AI_EXTRACTION=off`). It uses the function's own service identity, so there is no API
key to store.

1. Google Cloud console → project `gusgol-homing-dev` → enable **Vertex AI API**.
2. IAM: give the Functions runtime service account (usually
   `<project-number>-compute@developer.gserviceaccount.com`) the role **Vertex AI User**.
3. In `functions/.env`, set `AI_EXTRACTION=vertex`. `AI_MODEL` and `AI_LOCATION` can stay at their
   defaults (`gemini-3.5-flash-lite` on the US multi-region endpoint).
4. Redeploy the functions (step 4).
5. Capture a synthetic listing page with a fact in its text and a synthetic screenshot with legible
   facts. Confirm both can record AI-extracted facts and inspect the `Extraction finished` logs.
6. Check costs after a few days in Billing → Reports, filtered by Vertex AI.

## 6. Google Maps key for Android (issue #10)

**Unlocks:** the map view on Android. iOS uses MapKit and needs nothing.

1. Google Cloud console → project `gusgol-homing-dev` → *APIs & Services* → *Library* → enable
   **Maps SDK for Android**.
2. Get the debug signing SHA-1:

   ```bash
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android | grep SHA1
   ```

3. *APIs & Services* → *Credentials* → **Create credentials → API key**, then **Edit**:
   - *Application restrictions*: **Android apps**. Add package `com.gusgol.homing.dev` with that SHA-1.
     Add `com.gusgol.homing` and the release SHA-1 later (step 10).
   - *API restrictions*: **Restrict key** → only *Maps SDK for Android*.
4. Add it to `local.properties` (gitignored), never to a committed file:

   ```properties
   MAPS_API_KEY=AIza...
   ```

5. Rebuild and install (`./gradlew :androidApp:installDevDebug`). Then tell the agent, so it can
   check the map on Android and close #10.

## 7. Apple developer team (real iPhone, share extension, later App Store)

**Unlocks:**

- Running on your iPhone.
- The iOS share extension (links and images from Safari, WhatsApp and others).
- TestFlight.

1. Join the Apple Developer Program (paid), if you aren't in it already.
2. In Xcode → `iosApp` project → targets **iosApp** and **HomingShare** → *Signing & Capabilities*:
   - Pick your team.
   - Keep *Automatically manage signing*.
3. Register the App Groups when Xcode asks: `group.com.gusgol.homing.dev` (Debug) and
   `group.com.gusgol.homing` (Release).
4. In the Firebase iOS app settings, make sure the bundle id matches what Xcode signs (Debug uses the
   `.dev` id).

## 8. App Check (before inviting anyone outside the household)

**Unlocks:** protection against scripted abuse of Firestore, Storage and Functions. Native adapters are
wired (ADR 0011); deletion callables already enforce App Check in deployed environments, while emulator
builds skip attestation.

- Android: Firebase console → *App Check* → register the Android app with **Play Integrity** (for release
  builds; needs the app in a Play Console project, step 10). Debug builds (`devDebug`) use the App Check
  debug provider — register the debug token printed in Logcat under *Manage debug tokens* in the console.
- iOS: register the iOS app with **DeviceCheck** (ADR 0011; needs the Apple team, step 7). Simulator
  debug builds use the App Check debug provider — register the debug token in the console.
- Only turn on **Enforce** for Firestore and Storage after the app versions that send App Check tokens
  are in use. See [docs/operations.md](operations.md) for rollout details.

## 9. Production Firebase project (#14)

**Unlocks:** a separate prod environment. Today there is only dev.

1. Create the Firebase project, e.g. `gusgol-homing` (Blaze, with a budget as in step 2).
2. Register an Android app `com.gusgol.homing` and an iOS app with the release bundle id.
3. Enable Email/password sign-in, Firestore (same region as dev), and Storage.
4. Download the configs into the gitignored paths:
   - `androidApp/src/prod/google-services.json`
   - `iosApp/Config/prod/GoogleService-Info.plist`
5. Ask the agent to deploy rules, indexes and functions to prod. Prod deploys are never done without
   your go-ahead.

## 10. Store accounts and release signing (#14)

**Unlocks:** Play Store and App Store builds.

- **Google Play Console:** developer account (paid, one-time), then create the app `com.gusgol.homing`.
- **Android upload key:** create it yourself and keep it outside the repo (a password manager plus a
  backup):

  ```bash
  keytool -genkeypair -v -keystore ~/keys/homing-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
  ```

  CI reads it from GitHub Actions secrets that you add yourself (names will be listed in #14).
  Enrol in **Play App Signing**.
- **App Store Connect:** create the app record. For CI uploads, create an App Store Connect API key and
  store it as a GitHub secret.
- Add the release SHA-1s (upload and Play App Signing) to the Maps key (step 6) and to the Firebase
  Android app.

## 11. Keep secrets out of the repo (always)

Never commit:

- `local.properties`
- `google-services.json` and `GoogleService-Info.plist`
- Keystores and their passwords
- Service-account JSON files
- API keys

All of them are gitignored or kept in GitHub secrets. If one leaks, rotate it in its console first,
then clean up.

---

### Quick status

| Step | What | Status |
|---|---|---|
| 1 | Firebase dev basics | done |
| 2 | Blaze plan + budget | to do |
| 3 | Storage + rules | to do (needs 2) |
| 4 | Deploy Functions | to do (needs 2) |
| 5 | AI extraction | optional |
| 6 | Android Maps key | to do (blocks closing #10) |
| 7 | Apple team / App Groups | to do for devices |
| 8 | App Check | adapters wired; console setup to do |
| 9 | Prod Firebase project | later (#14) |
| 10 | Store accounts + signing | later (#14) |
