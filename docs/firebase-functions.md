# Firebase Cloud Functions

Homing's backend lives in `functions/`. It uses TypeScript and Node.js 22. Firebase loads the
compiled entry point `functions/lib/src/index.js`. All seven functions run in
`southamerica-east1`. The Auth deletion trigger uses the first-generation SDK. The Firestore
triggers and HTTPS callables use the second-generation SDK. See the [entry point](../functions/src/index.ts)
and [deletion handlers](../functions/src/deletion.ts).

## Function inventory

| Export | Trigger or request | Effect |
| --- | --- | --- |
| `extractListingFacts` | Write to `searches/{searchId}/listings/{listingId}` that leaves a new extraction attempt `pending` | Claims the attempt, checks quota and extracts facts from the URL or source image. Writes `done`, `partial` or `failed`. |
| `cleanUpDeletedListing` | Delete at `searches/{searchId}/listings/{listingId}` | Deletes Storage objects under the listing's prefix and recursively deletes Firestore subcollections, including ratings and comments. Skips cleanup if the listing exists again or a Search deletion job exists. |
| `deleteSearch` | Authenticated HTTPS callable with `{ searchId }` | Requires the Search owner. Creates `searchDeletions/{searchId}` and deletes the Search root in one transaction, cutting off client access before cleanup. |
| `deleteAccount` | Authenticated HTTPS callable using the caller's UID | Requires a sign-in within five minutes. Creates `accountDeletions/{uid}`, which locks the account out of Firestore and Storage while cleanup runs. |
| `queueDeletedAccount` | Individual Firebase Auth user deletion | Queues the same account cleanup for Auth deletions made outside the callable. Bulk Auth deletion does not emit these per-user events. |
| `purgeSearch` | Creation of a pending `searchDeletions/{searchId}` job or a change to its `retryRequestedAt` | Deletes the Search's Storage prefix and Firestore descendants, then marks the job complete. |
| `purgeAccount` | Creation of a pending `accountDeletions/{uid}` job or a change to its `retryRequestedAt` | Queues deletion of owned Searches, removes memberships and personal ratings and comments in surviving Searches, and deletes the user's profile, health probe, quota record and Auth identity. Shared listings and source media stay with surviving Searches. |

Both callables require App Check when deployed and return `{ accepted: true }` once the request is
queued. Account and Search jobs finish independently. Listing cleanup, the Auth deletion trigger
and the purge workers retry on failure. The [operations runbook](operations.md) covers retention,
monitoring and recovery. [ADR 0011](adr/0011-privacy-operations.md) records the access and data
retention decisions. The app exposes listing deletion. Search and account deletion are backend
callable contracts.

## Extraction behavior

The trigger atomically claims a pending attempt and charges the per-user and project quotas.
Duplicate deliveries skip a claimed attempt. Automatic platform retries are disabled for extraction.
A fresh attempt uses a new pending attempt number. Results are applied only to the matching attempt
and fill empty fields that a person has never edited. Partial and failed attempts preserve the
capture for manual entry.

- **URL capture.** The backend restricts outbound requests to public HTTP(S) addresses, validates
  redirects, checks robots policies and bounds the request. It parses structured data and page
  metadata first. When Vertex is enabled, Gemini can fill missing facts using evidence from the
  page. See [ADR 0005](adr/0005-listings-and-url-extraction.md).
- **Image capture.** With Vertex enabled, the backend reads the bounded original from
  `searches/{searchId}/listings/{listingId}/source/original.jpg`, validates the image bytes and
  records validated facts with AI provenance for review. With Vertex off, automatic image
  extraction reports `unavailable`. See [ADR 0006](adr/0006-image-capture-and-storage.md).

## Configuration and local checks

The checked-in `functions/.env` contains non-secret parameters. The Functions runtime service
identity authenticates to Vertex AI.

| Parameter | Default | Purpose |
| --- | --- | --- |
| `AI_EXTRACTION` | `off` | Set to `vertex` to enable Gemini for URL and image extraction. Keep it off in emulators. |
| `AI_MODEL` | `gemini-3.5-flash-lite` | Model used when Vertex is enabled. |
| `AI_LOCATION` | `us` | US multi-region endpoint for model inference. The functions themselves run in `southamerica-east1`. |

The adapter uses the stable Vertex AI API (`v1`) and requests schema-constrained JSON. When
changing the model, confirm that its endpoint supports image inputs and structured output.
See [Gemini 3.5 Flash-Lite](https://docs.cloud.google.com/gemini-enterprise-agent-platform/models/gemini/3-5-flash-lite)
and [Vertex AI endpoint locations](https://docs.cloud.google.com/gemini-enterprise-agent-platform/resources/locations#multi-region-endpoints).

From the repository root, install dependencies and run the Functions unit suite with Node.js 22.

```sh
npm --prefix functions ci
npm --prefix functions test
```

The unit suite compiles TypeScript and tests extraction, parsing, fetch safeguards and cleanup
helpers using local fixtures, fakes and HTTP servers. For Security Rules, deletion and quota
integration checks, see [CI and local equivalents](ci.md#run-the-checks-locally).

## Dev deployment

Use the explicit dev project `gusgol-homing-dev` for manual deployments. Blaze billing and the
default Storage bucket are prerequisites. For the deploy command and optional Vertex IAM setup,
see [owner setup](owner-setup.md#4-deploy-cloud-functions). For App Check, TTL and rollout order,
see the [operations runbook](operations.md#rollout-and-local-verification).

The predeploy hook in `firebase.json` compiles TypeScript. The Functions ignore rule is scoped to
the TypeScript source directory so the deployment archive includes `lib/src/index.js`. The
emulator suites exercise the local build directly.
