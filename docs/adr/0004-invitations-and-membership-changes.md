# ADR 0004: Invitations and membership changes

- Status: accepted
- Date: 2026-12-04
- Issue: #5

## Context

Issue #5 lets a Search owner invite collaborators, and lets members leave or be removed. Membership is the
access boundary for everything in a Search (AGENTS.md §2), so joining must be impossible without a valid
invitation, and removal must cut access immediately. Cloud Functions need the Blaze plan, which the dev
project does not have yet, so the design must be enforceable by Security Rules alone.

## Decision

**Invitation document:** `searches/{searchId}/invitations/{invitationId}` with `email` (lowercase),
`role` (`member`), `searchName`, `invitedBy`, `invitedByName`, `createdAt` (server time), and
`acceptedBy`, `acceptedAt`, `revokedAt` (null until set).

**Token:** the client generates 32 bytes from the platform's secure random source (`SecureRandom`,
`SecRandomCopyBytes`). The link carries the token as hex; the document id is `sha256(token)`. Nobody can
derive a usable link by reading the database, and the owner sees the link only once, right after creating
it. Link format: `homing://invite?s=<searchId>&t=<token>` (custom scheme, handled on Android by an intent
filter and on iOS by `CFBundleURLTypes`; a paste field covers messengers that don't open custom schemes).

**Who can do what (Security Rules):**

- Create: the owner only; exact keys; id is 64 hex chars; email is not the owner's; `searchName` matches the
  Search; `createdAt == request.time`.
- Read: `get` by the owner or by the account whose token email equals the invitation's email; `list` by the
  owner only. Anyone else gets permission-denied, which the client shows as an invalid link.
- Revoke: the owner sets `revokedAt` on a pending invitation.
- Accept: one batch of three writes, validated together with `getAfter`/`existsAfter`: the invitation gets
  `acceptedBy == caller` and `acceptedAt == request.time`; the Search's `memberIds` gains exactly the
  caller; `members/{caller}` is created with role `member` and the `invitationId`. The invitation must be
  pending, unrevoked, addressed to the caller's email, and younger than 7 days (`createdAt + 7d`).
- Remove: the owner deletes a non-owner member document and removes that uid from `memberIds` in one batch.
- Leave: a non-owner removes themself the same way. The owner can neither leave nor be removed, so a Search
  always has its owner. Ownership transfer is out of scope.
- Invitations are never deleted by clients (an audit trail until the deletion work in #13).

## Consequences

- No backend is needed; every guarantee is checked by `firebase/tests/invitations.rules.test.js`.
- Email is not sent by Homing. The owner shares the link through the system share sheet or by copying it.
- Binding to the email in the ID token trusts the auth provider's email. Email/password accounts can be
  created with an unverified address, so someone who registers an account with the invitee's address
  before the invitee does could accept. The risk is limited (they would also need the link). Requiring
  `email_verified` is a follow-up once email verification exists in the sign-up flow.
- Removed members lose read access at once; their local cache is not wiped until sign-out.
- When Cloud Functions are available, invitation email delivery and expired-invite cleanup can move there
  without changing the document shape.
