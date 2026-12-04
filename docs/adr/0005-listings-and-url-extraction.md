# ADR 0005: Listings and URL extraction

- Status: accepted
- Date: 2026-12-04
- Issue: #6

## Context

Issue #6 lets a member capture a listing by sharing or pasting a URL. Homing then extracts the facts that
are actually on the page. AGENTS.md §2 requires several things:

- Extraction is assistive.
- A failed extraction never blocks saving.
- The original URL is preserved.
- Nothing is fabricated.

AGENTS.md §6 requires fetching to happen on the backend with SSRF defenses, robots respect, limits,
deterministic parsing before any LLM, and validated, schema-constrained AI output.

The dev project is on the Spark plan, so Cloud Functions can be built and tested on the Emulator Suite but
not deployed until the owner moves it to Blaze.

## Decision

### Document

`searches/{searchId}/listings/{listingId}` has these fields:

- `source {type: 'url', url, host, capturedBy, capturedAt}`. Immutable after creation; `capturedAt` is the
  server time.
- `extraction {status, attempt, error, updatedAt}`:
  - `status` is one of `pending | processing | done | partial | failed`.
  - `error` is a stable code, e.g. `unreachable`, `robots_disallowed`, `too_large`, `nothing_found`.
- `facts`, with these keys:
  - Text: `title`, `description`, `address`, `neighborhood`, `city`, `state`.
  - `listingType` (`sale | rent`).
  - Money (`price`, `condoFee`, `iptu`) is `{amountMinor: int, currency: 'BRL'}`. Money is never a float.
  - `iptuPeriod` (`monthly | yearly`).
  - `areaM2` (number, m²).
  - Counts (`bedrooms`, `suites`, `bathrooms`, `parkingSpaces`), each 0–99.
  - `imageUrls` (at most 30).
  - `location {latitude, longitude}`.
  - Every key may be missing or null.
- `provenance {factKey: 'structured' | 'metadata' | 'text' | 'ai'}`: where an extracted value came from.
- `edited`: the fact keys a person set; the backend never overwrites them.
- `reviewed`: a person saved the review form.
- `createdBy`, `createdAt`, `updatedAt`.

### Who writes what (Security Rules)

- **Create:** any member, with exactly the keys above.
  - `source.capturedBy == createdBy == auth.uid`.
  - Extraction is `{pending, attempt 0}`, with empty provenance and server timestamps.
  - The URL must be `http(s)` and at most 2,048 chars.
- **Update by a member:**
  - Either facts, `edited` and `reviewed`, all validated.
  - Or a retry: `attempt + 1`, while `attempt < 3`, back to `pending`. A retry is allowed only from
    `failed` or `partial`, or from `pending`/`processing` that has not changed for 2 minutes.
  - `source`, `provenance`, `createdBy` and `createdAt` are immutable for clients.
- **Read:** members.
- **Delete:** denied for now (listing deletion with its media cascade is #8/#13).

### Backend (`functions/`, TypeScript, Node 22, `southamerica-east1` = the Firestore location)

`extractListingFacts` is a Firestore `onDocumentWritten` trigger. It runs when an attempt is `pending`.

1. It claims the attempt in a transaction: `pending` → `processing`, but only while the stored attempt still
   matches. Retries and duplicate deliveries therefore never extract twice.
2. It checks a per-user daily quota (`extractionQuotas/{uid}`, 50/day, backend-only).
3. It writes the outcome:
   - The backend fills only facts that are empty and not in `edited`.
   - `done` needs a title, a price, and an area or bedroom count. `partial` means some facts were found.
     `failed` comes with an error code.

**Fetching (`safe-fetch.ts`, `url-safety.ts`):**

- URLs:
  - http(s) only, ports 80/443, no credentials.
  - No IP literals, and no `localhost` / `.local` / `.internal` / metadata hostnames.
  - Every DNS answer must be a public unicast address. The check runs inside the socket's lookup, so DNS
    rebinding can't swap in a private address after validation.
- Redirects are followed manually (at most 5), and each hop is validated again.
- Limits: 12 s total, 3 MB body, HTML/XHTML content types only. User agent `HomingBot`.
- `robots.txt` is checked before fetching, and again when a redirect changes the origin. A 4xx `robots.txt`
  allows; 5xx or unreachable disallows.
- Login, paywall, 401/403 and 429 responses end as failures. Nothing tries to get around them; the
  screenshot capture in #7 is the fallback.

**Parsing (`parse.ts`), deterministic first:**

1. JSON-LD (`schema.org` offers, floor size, rooms, address, geo).
2. Meta / Open Graph tags.
3. Labelled pt-BR text ("Condomínio R$ 850", "112 m²", "3 dormitórios").

Two different values for the same fact count as ambiguous and are dropped, never guessed.

**AI (`ai.ts`, `vertex.ts`):** optional. It is off unless the `AI_EXTRACTION` parameter is `vertex`.

- Gemini on Vertex AI runs with the function's service identity, so no key is shipped or stored.
- It fills only facts still missing, from bounded page text.
- Its output is JSON-schema constrained and validated with zod.
- A value is kept only if its evidence quote appears verbatim in the page, and the value appears in the quote.
- Page text is passed as untrusted data, with a system prompt that gives it no authority.

### Client

- The share sheet (Android `ACTION_SEND text/plain`; the iOS `HomingShare` share extension) and a paste
  field both lead to the capture screen. The first `http(s)` URL in the text is used.
- The listing is saved at once with `pending` status. Its review screen updates live, lets the person type
  any field while extraction runs (typed fields are never overwritten), and offers *Tentar novamente* when
  `canRetry`.
- The iOS extension stores the shared text in the App Group (`HOMING_APP_GROUP`), and the app picks it up
  when it becomes active. Without a signing team the group is unavailable, so sharing on a device needs one.

## Consequences

- Captures work offline: the write is queued locally and extraction happens when it syncs.
- Until Functions are deployed (Blaze), captured listings stay `pending` in dev. People enter the facts
  manually, and after 2 minutes the retry button appears (and does nothing more until a backend exists). On
  the emulators the full flow runs.
- No portal-specific parsers: we have no licensed fixtures. The generic JSON-LD/meta/text pipeline is
  tested with synthetic pages.
- Geocoding addresses to coordinates is not done here; it belongs to the map issue (#10). Listings without
  `location` stay in the list.
