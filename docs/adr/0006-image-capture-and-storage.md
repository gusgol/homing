# ADR 0006: Image capture and source images in Storage

- Status: accepted
- Date: 2026-12-04
- Issue: #7

## Context

Some sites block anonymous fetching, and many listings arrive as screenshots or photos in a messenger.
Issue #7 makes a screenshot or photo a first-class way to capture a listing (AGENTS.md §6). AGENTS.md §2
requires three things here:

- The uploaded image, the source type and the capture time are preserved.
- Extraction never blocks saving.
- Nothing is fabricated.

ADR 0005 already defines the listing document and the extraction trigger. This ADR adds the image source.

## Decision

### Capture on the client

- **Picking:** the system photo picker (Android `PickVisualMedia`, iOS `PHPickerViewController`). Both work
  without a photo-library permission. Screenshots live in the photo library, so there is no in-app camera
  in this slice.
- **Sharing:** an image shared into Homing (Android `ACTION_SEND image/*`; iOS `HomingShare`, which writes
  the file into the App Group) opens the same capture screen.
- **Preparing the image:** the app reads at most 40 MB from the source. It decodes the image (Android
  applies the EXIF rotation), scales it to at most 2048 px on the longest side, and re-encodes it as JPEG.
  Re-encoding also strips EXIF metadata such as GPS. `CapturedImage` (domain) then accepts only a
  non-empty JPEG of at most 5 MB.
- **Saving:** the image is uploaded first and the listing document is created afterwards, so a listing
  never points at a missing file. The upload is not queued offline: without a connection the person sees
  an error and the picked image stays on screen to try again.

### Storage

- **Path:** `searches/{searchId}/listings/{listingId}/source/original.jpg`. The listing id is generated
  on the client before the upload.
- **Storage Security Rules:**
  - Reading and creating need Search membership, checked with `firestore.get` on the Search document.
  - The file is created once and must be `image/jpeg`, 1 byte to 5 MB.
  - Update and delete are denied to clients.
  - Every other path is denied.

### Listing document

- `source` is `{type: 'image', imagePath, capturedBy, capturedAt}`. It has no `url` or `host`.
- In the Firestore rules, `imagePath` must equal the listing's own Storage path. The rest of the document
  follows ADR 0005.

### Backend

`extractListingFacts` handles `source.type == 'image'`:

- It derives the Storage path from the trigger's ids and never trusts the stored string.
- It checks that the file exists and is at most 5 MB, downloads it, and checks the magic bytes
  (JPEG/PNG/WebP).
- With AI on (`AI_EXTRACTION=vertex`), it sends the image inline to Gemini with a system prompt that gives
  the image's text no authority. The output is schema-constrained and validated. A value is kept only if
  it appears in its own evidence quote. Provenance is `ai`.
- With AI off, the listing ends `failed` with the error `unavailable`, and the person fills in the facts by
  hand. An unreadable file ends `failed` with `unreadable_image`.

### Retention

- The original image is kept for as long as its listing exists, so members can always check what was
  captured.
- It is deleted on the backend when the listing or its Search is deleted (the cascade in #13).
- An upload whose listing document was never created (the app was closed between the two steps) is an
  orphan. A scheduled backend clean-up of orphans older than a day belongs with #13.

## Consequences

- Image listings need Cloud Storage. The dev project doesn't have Storage set up yet (console *Get started*,
  which may need the Blaze plan). Until then, image capture works only on the emulators.
- Until AI is turned on, image listings are filled in by hand. The original stays next to the form.
- *Tentar novamente* stays available for `unavailable`: once AI is turned on, a retry reads the image
  (bounded by the 3-attempt limit).
