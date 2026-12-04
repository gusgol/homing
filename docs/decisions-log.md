# Decisions log (backlog run 04–14)

Decisions made on the product owner's behalf while working through the backlog in one run, following the
recommended option whenever a question came up. Each entry: the decision, why, and how to revisit it.
Foundational decisions also get an ADR in `docs/adr/`; this log links to them.

## Run setup (2026-12-04)

- **Git flow:** one branch per issue, validated, then fast-forwarded into `main` and pushed. Issues are
  closed with a completion-report comment. (AGENTS.md asks for a PR per issue; the owner asked for a
  single uninterrupted run, so PR review is skipped. Revisit: open PRs again for normal work.)
- **Firebase deploys:** rules, indexes, and functions are deployed to `gusgol-homing-dev` as each issue
  needs them. No other project is touched (prod does not exist yet).
- **Blaze-only work:** Cloud Functions need the Blaze plan, which is a billing change the owner must make.
  Until then functions are built and tested on the emulators and their deploy is recorded as blocked.
- **AI extraction provider:** Gemini via Vertex AI, called only from Cloud Functions with the project's
  service account (no API key in the client or the repo).
- **Maps:** Google Maps on Android (key supplied by the owner, never committed), Apple MapKit on iOS
  (no key).
- **Test accounts:** created in the dev project only, listed below so they can be deleted later.

### Test accounts in gusgol-homing-dev

| Email | Created for |
|---|---|
| homing-e2e-20261204000607@example.com | #3 real-project smoke test |

## 04 — Create and manage Searches (#4)

Data model and rules: [ADR 0003](adr/0003-search-data-model-and-membership.md).

- **Navigation:** the bottom bar has *Buscas* and *Perfil*. The design's *Mapa* tab waits for the map
  issue (#10) so it never shows an empty tab. *Perfil* holds sign-out (the temporary home screen is gone).
- **Editing:** any member can edit the name and description; owner-only edits weren't asked for and the
  Search is a shared workspace. Revisit if roles get more meaning in #5.
- **Deleting a Search:** not in this slice. It needs a backend cascade, which belongs to #13.
- **Search card cover:** a tonal placeholder with a house icon until listings (and their photos) exist.
  Listing counts and status chips from the B1 design join the card in later issues.
- **Create/edit form:** a full screen in the same style as the sign-in forms (no Stitch screen exists for
  it), not a bottom sheet.
- **Offline writes:** reported as done after 8 s without a server acknowledgement; the local cache already
  shows them and they sync later (see ADR 0003).
- **Privacy fix found in testing:** the Firestore local cache is cleared on sign-out, so a second account on
  the same device can't see the first account's cached Searches.

## 05 — Invite and manage collaborators (#5)

Data model and rules: [ADR 0004](adr/0004-invitations-and-membership-changes.md).

- **No Cloud Functions:** invitations are enforced by Security Rules only, because Functions need the Blaze
  plan (your billing decision). Nothing in the design has to change when Functions arrive.
- **Link, not email:** Homing doesn't send emails. The owner gets a link to share (share sheet) or copy.
  The invited person opens it, or pastes it under *Abrir convite* on the Searches screen.
- **Bound to the invitee's email:** only the account signed in with the invited address can accept. Other
  accounts see "invalid invite"; the owner sees "this invite is for another account".
- **7-day expiry**, checked by the rules; the owner can revoke pending invites at any time.
- **Link shown once:** only a hash of the token is stored, so a lost link means creating a new invite.
- **Roles:** one owner plus members. The owner invites and removes; members can leave; the owner can't
  leave or be removed. Ownership transfer isn't supported yet.
- **Pending invites** are visible to the owner only.
- **Editing** stays open to every member (as in #4).
- **Known risk:** accounts aren't email-verified yet, so someone who registers the invitee's address first
  could accept if they also got the link. Follow-up: require verified email once sign-up verifies it.
- **Custom scheme `homing://`** instead of https App Links / Universal Links, which need a hosted domain.

## 06 — Capture a listing from a URL (#6)

Data model, rules and backend: [ADR 0005](adr/0005-listings-and-url-extraction.md).

- **Save first, extract after:** the listing is saved the moment you tap *Salvar e revisar*, with the
  original link. Extraction runs on the backend (a Firestore trigger) and fills fields live. Nothing you
  type is ever overwritten.
- **Functions not deployed (blocked):** they need the Blaze plan (your billing decision).
  - Built and tested on the emulators, including the full capture → extraction → failure path.
  - In dev, captured listings stay in *Lendo o anúncio…*: you fill the facts by hand, and *Tentar novamente*
    appears after 2 minutes.
  - To enable: upgrade to Blaze, then `firebase deploy --only functions --project gusgol-homing-dev`.
- **Deterministic parsing first, AI off by default:**
  - Parsing goes JSON-LD → meta tags → pt-BR labelled text.
  - Gemini on Vertex AI is behind `AI_EXTRACTION=vertex` (`functions/.env`). Even then, a value is kept only
    if its quote is literally on the page.
  - I left it off so dev never incurs AI cost without you deciding.
- **No portal-specific parsers** (ZAP, VivaReal, etc.): we have no licensed fixtures and portals change
  markup often. All tests use synthetic pages.
- **Polite fetching:**
  - User agent `HomingBot`.
  - robots.txt respected: a missing file allows; a 5xx disallows. An unreachable site reports
    "unreachable", not "robots".
  - Login walls and 401/403/429 responses fail honestly (no bypass). Screenshot capture (#7) is the fallback.
- **Limits:**
  - 3 attempts per listing.
  - 50 extractions per user per day.
  - 12 s, 3 MB, and 5 redirects per fetch.
  - Region `southamerica-east1`, the same as Firestore.
- **No Stitch screen for capture/review:** designed in the existing style.
  - The capture screen is a full-screen form like the Search editor.
  - The review screen is a single scrolling form with sections (Valores, Características, Localização), a
    status card, and the source link in mono.
- **Listing type and IPTU period** are chips (Venda/Aluguel, Mensal/Anual), never guessed by the client.
- **Share sheet:** Android receives shared text directly.
  - The iOS share extension (`HomingShare`) hands the link to the app through an App Group. On a real
    device this needs your Apple team and the group `group.com.gusgol.homing.dev` (Debug) /
    `group.com.gusgol.homing` (Release).
  - On the simulator the extension builds and embeds, but I didn't drive Safari's share sheet.
- **From the share sheet with several Searches,** you pick the Search. With only one, it's chosen
  automatically.
- **Search workspace list:** a simple list of listing cards (title, price, metrics, source host, status).
  It's a precursor of the full list in #9 and has no photos yet.
- **Delete listing:** not in this slice (rules deny it); it arrives with #8/#13.
- **Geocoding:** not done here. Coordinates come only from the page's structured data. Addresses are
  geocoded in #10.
- **`functions/.env` is committed:** it holds only non-secret parameters, so deploys and emulators don't
  prompt. Secrets never go there.
