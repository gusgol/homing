# ADR 0003: Search data model and membership

- Status: accepted
- Date: 2026-12-04
- Issue: #4

## Context

A Search is the shared workspace that owns listings, ratings, comments, and statuses (AGENTS.md §2).
Membership defines access to everything inside it. Issue #4 asks to create, list, open, and edit Searches.
Every later issue (collaborators, listings, ratings) builds on the shape and rules chosen here.

## Decision

**Documents**

- `searches/{searchId}`: `name` (1–80 chars), `description` (null or up to 500 chars), `ownerId`,
  `memberIds` (array of uids), `createdAt`, `updatedAt` (server timestamps).
- `searches/{searchId}/members/{uid}`: `uid`, `role` (`owner` for now), `displayName`, `joinedAt`.

`memberIds` duplicates the members subcollection on purpose. A Firestore rule can't query a subcollection,
and a list query needs a field it can filter on (`memberIds array-contains uid`, ordered by `updatedAt`
desc, backed by a composite index). The members subcollection carries per-member data (role, name) that
the array cannot hold.

**Creation** is one client batch: the Search document plus the owner's member document. The rules check
the two together with `getAfter`, so neither can exist without the other:

- the Search's `ownerId` is the caller and `memberIds == [caller]`;
- the member document is the caller's own, with role `owner`, and is only accepted while the Search does
  not exist yet. This blocks joining an existing Search by writing a member document;
- exact key sets, length limits, and `request.time` timestamps.

The client generates the Search id so the batch can reference it.

**Access**

- Read a Search: only when the caller is in `memberIds`. A list query must carry the same filter.
- Read the member list: members only.
- Edit: any member, and only `name`, `description`, and `updatedAt` (equal to `request.time`).
  `ownerId`, `memberIds`, and `createdAt` are immutable from the client.
- Delete: denied from the client. Deleting a Search must cascade (listings, images, ratings, comments),
  so it will be a backend operation (#13).
- Member documents can't be updated or deleted from the client yet. Invitations and removal arrive with
  #5, which extends these rules.

**Client behaviour**

- Offline writes: Firestore applies the write to the local cache immediately, but the write call only
  returns on server acknowledgement. The repository waits up to 8 s, then reports success; the write syncs
  later and the UI already shows it from the cache.
- The Firestore local cache is cleared on sign-out (terminate, then `clearPersistence`). Without this a
  second account on the same device could read the first account's cached Searches.
- A Search the caller can't read is shown as "not found", without telling it apart from one that doesn't
  exist.

## Consequences

- Adding a member (#5) means updating `memberIds` and creating a member document in one write, and
  extending the rules for that path. Invites will likely need a backend callable so a non-member can't
  add themselves.
- Listing collections (`listings`, `ratings`, `comments`) can reuse the `isSearchMember` helper, which
  reads the parent Search document (one extra document read per rule evaluation).
- `memberIds` is bounded by the Firestore document size; household Searches stay far below that.
