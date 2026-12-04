# ADR 0011: Data deletion and extraction safeguards

- Status: accepted
- Issue: #13

A listing and its evaluations and media follow the existing cleanup in ADR 0007.
Leaving a Search or removing a participant atomically deletes the membership document and revokes access,
as specified in ADR 0004. Shared listings, ratings and comments remain in the Search when someone leaves.

The owner can request deletion of a Search through an authenticated, App Check-protected callable.
The transaction deletes the Search root and creates a server-only cleanup job. Removing the root cuts
off access before the worker deletes descendants and Storage objects. The job reserves the ID during cleanup.

A recently reauthenticated person can request deletion of their own account. Individual Firebase Auth deletion
also starts the same cleanup. The server-only job blocks that account from Firestore and Storage while
cleanup runs, including clients with outstanding ID tokens. Owned Searches are queued for deletion.
In surviving Searches, the worker removes memberships, including stale membership documents, plus the
person's ratings and comments. Shared listings and their media stay in the Search with opaque audit IDs.
The profile, health probe, quota document and Auth identity are deleted. Invitation records remain with
their Search until its deletion. Account jobs and Search jobs finish independently.

Extraction uses server-only counters for an authenticated capture's owner and for the project. App Check
attests the writes that submit URL and image work through Firestore and Storage. The Firestore trigger
itself consumes platform events. Its Admin SDK operations bypass client rules. Android uses Play Integrity
and iOS uses DeviceCheck. Emulator builds skip attestation and use synthetic local data.

See the [operations runbook](../operations.md) for rollout, retention and recovery.
