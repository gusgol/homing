# ADR 0002: Authentication and user profile bootstrap

- Status: accepted
- Date: 2026-12-04
- Issue: #3

## Context

Homing needs an identity before any private Search can exist. Issue #3 asks for sign-in/sign-out, restored
sessions, a minimal `users/{uid}` profile created idempotently, explicit loading/error states, protection
against expired or revoked sessions, and Security Rules for user data. It also says not to ship a provider
without a working end-to-end flow. The Stitch designs (A1–A4) show email/password, a Google button, and a
terms checkbox.

## Decision

**Provider for the MVP slice: email and password only** (Firebase Auth via GitLive, ADR 0001), with
password reset by email.

- Google sign-in is not shipped yet. It needs native SDKs on both platforms (Credential Manager on Android,
  GoogleSignIn on iOS), OAuth clients, SHA fingerprints, and a URL scheme. Following the issue, the button is
  left out until that flow works end to end. Sign in with Apple is out of scope (no Apple developer setup yet).
- Updated 2026-12-07: email/password registration requires explicit acceptance of the Terms of Use and
  Privacy Policy. The checkbox starts unchecked. The approved documents must be accessible from the
  registration form before release.
- Anonymous Firebase sessions are not Homing accounts: the auth adapter reports them as signed out.

**Session model** (`core.domain.auth.AuthSession`): one app-scoped state machine derived reactively from the
provider's auth-state flow: `Loading → SignedOut | SignedIn | ProfileSetupFailed`.

- When a user appears, the session first verifies it (`reload`). If the account was disabled or deleted, it
  signs out and reports `SignedOut(sessionExpired = true)`. If verification cannot complete (offline, 5 s
  timeout), the session is kept; the provider re-checks on token refresh.
- Then it bootstraps the profile. An offline failure does not block a restored session (retried next start);
  a rejection shows a recoverable error screen with retry and sign-out.
- Signed-out and signed-in destinations live in separate Navigation 3 back stacks chosen by the session state,
  so protected screens cannot be reached or restored without a session.

**Profile document** `users/{uid}`: `uid, displayName, email, avatarUrl, createdAt, updatedAt`. It is written
by the client in a Firestore transaction (create if missing, otherwise update), so repeated or concurrent
bootstraps keep one document and its original `createdAt`. A null provider value never erases a stored one.
Rules (`firebase/firestore.rules`, tested in `firebase/tests`): owner-only `get`; no `list`; exact key set;
`uid` equals the document id; server timestamps; `uid` and `createdAt` immutable; client deletes denied.

**Account deletion** is not in this slice. It depends on the account/data deletion issue: deleting the Auth
user must cascade on the backend (profile, memberships, Searches the user owns), so it will be a Cloud
Function, and client deletes of `users/{uid}` stay denied.

## Consequences

- Adding Google or Apple later means a new `AuthRepository` method plus native adapters; the session,
  profile bootstrap, rules, and navigation do not change.
- The profile is client-written, so the rules are the only guard on its shape. A backend trigger could own it
  later if more fields need trust.
- The real dev project (`gusgol-homing-dev`) still needs its Firestore database created and the
  Email/Password provider enabled before the app works outside the emulators.
