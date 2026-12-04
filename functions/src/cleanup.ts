/**
 * Clean-up after a listing is deleted (ADR 0007). Everything a listing owns lives under its own Storage
 * prefix and Firestore document, so deleting both is complete and idempotent.
 */

/**
 * The Storage prefix holding every file of one listing. The trailing slash matters: listing `l1` must not
 * match `l10`.
 */
export function listingStoragePrefix(searchId: string, listingId: string): string {
  return `searches/${searchId}/listings/${listingId}/`;
}

export interface ListingCleanupDeps {
  /** Deletes every Storage object whose name starts with the prefix. */
  deleteFiles(prefix: string): Promise<void>;
  /** Deletes the listing's subcollections (ratings, comments) and anything below them. */
  deleteChildren(path: string): Promise<void>;
}

/** Deletes a deleted listing's original image and child documents. Safe to run more than once. */
export async function cleanUpListing(
  deps: ListingCleanupDeps,
  searchId: string,
  listingId: string,
): Promise<void> {
  await deps.deleteFiles(listingStoragePrefix(searchId, listingId));
  await deps.deleteChildren(`searches/${searchId}/listings/${listingId}`);
}
