# ADR 0007: Listing details, edit audit, and deletion

- Status: accepted
- Date: 2026-12-04
- Issue: #8

## Context

Issue #8 turns a saved listing into the household's source of truth. It asks for these things:

- Show everything known about the listing.
- Never present an unknown value as zero.
- Let members correct facts, and record who changed them.
- Open the original listing.
- Delete a listing, with its media and child data, according to the retention rules.

AGENTS.md §9 requires deletion to cascade on the backend.

## Decision

### Detail screen

Tapping a listing in a Search opens a read-only detail screen. The review form (ADR 0005) is the editor.
It is titled *Editar imóvel* once a listing has been reviewed.

The screen shows:

- **Photos:** from `facts.imageUrls`, https only.
- **Header:** title, type and price.
- **Extraction status card:** only while extraction runs, after it failed, or when it was partial and
  nobody has reviewed it yet. *Tentar novamente* is offered when allowed.
- **Facts:** values, details and location, with a note when automatic values are still unconfirmed and a
  marker on AI-suggested values.
- **Description.**
- **Source:** the link with *Abrir anúncio* (opened by the system), or the original image.
- **History:** *Adicionado por …, há …* and *Editado por …, há …*.

An unknown value always reads *Não informado*. Zero is shown as `0`.

Listing photos load from the portals with Coil 3 (Ktor engine: OkHttp on Android, Darwin on iOS). The
image loader is registered explicitly at the app root.

### Edit audit

- Saving facts writes `updatedBy` (the editor's uid) with `updatedAt`.
- The Firestore rules require `updatedBy == request.auth.uid` on every fact edit, so authorship can't be
  spoofed or left out.
- The backend never writes `updatedBy`. Captures don't set it, so it is absent until someone saves the
  facts.
- `updatedAt` also moves when extraction writes. "Editado …, há …" can therefore be later than the person's
  edit if a retry ran afterwards.

### Deletion

- **Who:** the member who added the listing (`createdBy`), or the Search owner. Other members can edit
  but not delete. Enforced by the rules and mirrored by `Listing.canBeDeletedBy` for the UI.
- **Client:** deletes only the listing document, after a confirmation dialog. The delete is optimistic:
  offline, the listing disappears at once and the delete syncs later.
- **Backend:** `cleanUpDeletedListing` (an `onDocumentDeleted` trigger, retried on failure) does two
  things:
  - It deletes every Storage object under `searches/{searchId}/listings/{listingId}/`. The trailing slash
    keeps a sibling such as `l10` from matching `l1`.
  - It recursively deletes the listing's subcollections (ratings and comments, from #11).

  Both steps are idempotent. An extraction still in flight for a deleted listing finds no document and
  writes nothing.

## Consequences

- Until Functions are deployed (Blaze), deleting a listing in dev removes the document but leaves its
  original image in Storage. The emulators run the full cascade.
- Coil 3.6.3 is built against an older skiko than Compose 1.13 ships. The Compose compatibility check
  prints a warning. Photos were verified to load on the iOS simulator; revisit when Coil publishes a build
  for Compose 1.13.
- Deleting a Search (and its listings) remains #13.
