# ADR 0008: Search map, map providers, and coordinates

- Status: accepted
- Date: 2026-12-04
- Issue: #10

## Context

Issue #10 adds a map of a Search's listings. It asks for several things:

- List and map switching without losing context.
- The map as a projection of the same listings, not separate storage.
- Markers only for validated coordinates, with a legible strategy for nearby listings.
- A count of listings that can't be placed.
- Restricted keys.
- Geocoding only from precise evidence.

AGENTS.md §2 forbids fabricating coordinates. Earlier defaults (decisions log) chose Google Maps on
Android and Apple MapKit on iOS.

## Decision

### One collection, two projections

The workspace keeps one listings feed (`ListingRepository.listings`). The map uses the pure function
`mapProjection(listings)` in `core.domain`. It splits the feed into:

- **Pins:** listings whose `facts.location` passes `GeoPoint.isMappable()`. Values must be finite and
  in range, and 0,0 is rejected as a "no location" placeholder.
- **Unlocated listings:** everything else. The map counts them and offers *Ver na lista*.

Every listing ends up in exactly one of the two.

### Nearby listings

Listings within 25 m of a pin's first listing join that pin. This covers units in the same building.
The marker sits at the first listing's own coordinates, never an average, so no new location is
invented. Selecting it opens a preview that lists every listing at that spot. Each row opens the
listing detail.

Zoom-based clustering is not used. The 25 m merge removes the overlapping markers that make a map
illegible, and the platforms handle the rest. Revisit this once Searches reach hundreds of listings.

### Platform maps

`NativeListingMap` and `isListingMapAvailable` are `expect` composables in `:core`, with the
platform SDKs in platform source sets only:

- **Android:** `maps-compose` and `play-services-maps`.
  - The key comes from `MAPS_API_KEY`: a Gradle property, an environment variable, or `local.properties`.
  - It is injected through a manifest placeholder and is never committed.
  - A build without a key shows *Mapa indisponível nesta versão* instead of a blank map, and the list
    keeps working.
- **iOS:** MapKit through `UIKitView`. No key is needed.
  - The initial camera is a region computed from the coordinates, because the view may not have a
    size yet when it is created.

The workspace takes the map as a slot (`MapSlot`), so UI tests use a stand-in map.

### State

List or map, and the selected marker, live in `SearchWorkspaceViewModel` (`WorkspaceViewState`).
They survive opening a listing and coming back. A selection whose listings disappear simply closes.

### No geocoding yet

Coordinates only come from sources that state them. Geocoding an address would need these things:

- A provider key on the backend.
- A precision check: a street number, not just a neighborhood.
- Provenance (`FactSource`) marking the value as derived.
- Functions deployed on Blaze.

That is a follow-up. Until then, a listing without stated coordinates stays in the list, and the map
explains why.

## Key restrictions (Android)

The owner creates the Google Maps key in the Google Cloud project and restricts it:

- **Application restriction:** Android apps, with package `com.gusgol.homing.dev` (and later
  `com.gusgol.homing`) plus the signing certificate SHA-1.
- **API restriction:** *Maps SDK for Android* only.

## Consequences

- Maps work on iOS with no setup. Android needs the key described above.
- Coordinates are rare until geocoding exists, so most Searches will show the map's "unlocated" note.
- Domain tests cover eligibility, merging, and selection lookup. UI tests on the iOS simulator cover
  switching, the unlocated note, the empty and unavailable states, marker selection, and the preview.
