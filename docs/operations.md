# Homing operations

## Deletion and retention

| Data | Lifetime |
| --- | --- |
| Listing, original image, ratings and comments | Until the listing or Search is deleted. A listing can be deleted by its creator or the Search owner. |
| Search and all Firestore and Storage descendants | Until its owner deletes it or deletes their account. |
| Membership | Until removal, leaving, Search deletion or account deletion. Leaving preserves shared work. |
| User profile, Auth account, ratings and comments | Until account deletion. Shared listing sources, media and opaque audit IDs remain with the surviving Search. |
| Invitations | Usable for seven days. Records remain in the Search until its deletion. |
| Extraction quota | UTC-day counters. User counters expire 48 hours after the last admitted attempt. |
| Completed deletion jobs | 30 days for duplicate delivery and diagnostics. Failed jobs have no expiry until recovered. |
| Operational logs | Configure 30-day retention and limit access to operators. |

The callable `deleteSearch` in `southamerica-east1` takes `{searchId}` from the owner. The callable
`deleteAccount` uses the caller's own identity and requires an Auth sign-in within five minutes.
Both return `{accepted: true}` when queued. Individual Auth deletions also enqueue cleanup.
Use individual deletion for operator-assisted requests because bulk Auth deletion does not deliver
per-user events. The app currently exposes listing deletion and member removal. Search and account
deletion are backend callable contracts.

Firestore TTL must be enabled on `expiresAt` for `searchDeletions`, `accountDeletions` and
`extractionQuotas`. TTL is asynchronous. A missing `expiresAt` on a job means work is still pending.
Investigate jobs that remain pending after 15 minutes. Find the worker event using the timestamp and
restricted function logs. After correcting the cause, set `retryRequestedAt` on the pending job to the current server timestamp. This starts
the worker again and preserves the access lock. Verify the intended descendants and media prefix before reconciling a job.

Check for old uploads with no corresponding listing when reviewing storage usage. Capture uploads the
original before creating the Firestore record. Remove confirmed abandoned uploads after a 24-hour grace
period using the object's generation as a deletion precondition. Search cleanup covers abandoned uploads
under its own prefix.

Dev has no backup recovery commitment. Before onboarding households, document and verify the backup and
restore configuration. Use restricted access and no more than seven days of Firestore and Storage backup
retention. Replay deletions after a restore before reopening access. Confirm bucket soft delete,
versioning and retention settings before promising permanent erasure.

## Limits and monitoring

- Each UID can start 50 attempts per UTC day and the project can start 500. Both counters are charged
  atomically when the trigger claims its attempt. Duplicate deliveries cannot re-run a claimed attempt.
- URL fetches allow up to 3 MiB, use a 12-second request deadline and follow at most five redirects per
  fetch. Image reads allow up to 5 MiB and have a 15-second deadline. The extraction function runs at most
  90 seconds. Each admitted attempt can make one model call with a 25-second timeout and at most 1,024
  output tokens.
- Filter Cloud Logging on `Extraction finished`. Count by `status`, `category` and `sourceType`,
  track p95 of `latencyMs`, and sum `modelCalls`, `inputTokens` and `outputTokens` as cost indicators.
  Use Cloud Billing and Vertex usage for actual spend. Treat provider timeouts as attempted model calls
  even if token counts are unavailable. Keep correlation IDs out of metric labels.
- Investigate rising failures or quota saturation using correlation IDs and categories. Set a billing
  budget alert. To interrupt model costs, set `AI_EXTRACTION=off` and redeploy the extractor.

## Rollout and local verification

Register the Android signing fingerprints and Play Integrity provider, plus the iOS bundle IDs with
DeviceCheck, in Firebase App Check. Debug Android builds and debug iOS simulators use the debug provider
and can register a private debug token in the Firebase console.
Deploy compatible apps first, inspect App Check request metrics, then enforce App Check on Firestore
and Storage in the Firebase console. The callables require App Check in deployed environments.
Allow Storage Rules to read Firestore in the console when prompted. Deploy the Rules and indexes
before exercising deletion. Confirm the Functions plan, worker permissions and default bucket.

Use the [local CI commands](ci.md#run-the-checks-locally) to run the Functions unit suite, Rules
tests, and deletion and quota integration checks with synthetic data in `demo-homing`.
See the [Cloud Functions reference](firebase-functions.md) for callable contracts and trigger behavior.

References: [Android App Check](https://firebase.google.com/docs/app-check/android/play-integrity-provider),
[Apple DeviceCheck](https://firebase.google.com/docs/app-check/ios/devicecheck-provider),
[Firebase App Check enforcement](https://firebase.google.com/docs/app-check/enable-enforcement).
