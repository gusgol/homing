package com.gusgol.homing.core.domain.listing

import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** An amount in integer minor units (centavos for BRL). Money is never floating point. */
data class Money(
    val amountMinor: Long,
    val currency: String = BRL,
) {
    companion object {
        const val BRL = "BRL"
    }
}

enum class ListingType { Sale, Rent }

enum class IptuPeriod { Monthly, Yearly }

/** Coordinates are only ever stored when the source states them explicitly; never inferred. */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
)

/**
 * Facts about a property. Every field may be missing: extraction is assistive, and a listing with no
 * facts at all is still a valid listing.
 */
data class ListingFacts(
    val title: String? = null,
    val description: String? = null,
    val listingType: ListingType? = null,
    val price: Money? = null,
    val condoFee: Money? = null,
    val iptu: Money? = null,
    val iptuPeriod: IptuPeriod? = null,
    /** Private area in square metres. */
    val areaM2: Double? = null,
    val bedrooms: Int? = null,
    val suites: Int? = null,
    val bathrooms: Int? = null,
    val parkingSpaces: Int? = null,
    val address: String? = null,
    val neighborhood: String? = null,
    val city: String? = null,
    val state: String? = null,
    val imageUrls: List<String> = emptyList(),
    val location: GeoPoint? = null,
)

/** The fact fields, as named in Firestore and in provenance. */
enum class FactField(
    val key: String,
) {
    Title("title"),
    Description("description"),
    ListingType("listingType"),
    Price("price"),
    CondoFee("condoFee"),
    Iptu("iptu"),
    IptuPeriod("iptuPeriod"),
    Area("areaM2"),
    Bedrooms("bedrooms"),
    Suites("suites"),
    Bathrooms("bathrooms"),
    Parking("parkingSpaces"),
    Address("address"),
    Neighborhood("neighborhood"),
    City("city"),
    State("state"),
    Images("imageUrls"),
    Location("location"),
    ;

    companion object {
        fun fromKey(key: String): FactField? = entries.firstOrNull { it.key == key }
    }
}

/** Where an automatically filled fact came from. */
enum class FactSource {
    /** schema.org JSON-LD or other structured data in the page. */
    Structured,

    /** OpenGraph and HTML meta tags. */
    Metadata,

    /** Patterns in the page's visible text. */
    Text,

    /** The AI extractor: from a page only with a quote found in it; from an image, read by a vision model. Worth a second look. */
    Ai,
}

enum class SourceType { Url, Image }

data class ListingSource(
    val type: SourceType,
    /** The original URL, kept even when extraction fails. */
    val url: String?,
    val host: String?,
    /** Storage path of the original screenshot or photo, for [SourceType.Image]. */
    val imagePath: String? = null,
    val capturedBy: String,
    /** Null only while the capture waits for the server timestamp. */
    val capturedAt: Instant?,
)

enum class ExtractionStatus { Pending, Processing, Done, Partial, Failed }

/** Why the backend could not (fully) read a source. */
enum class ExtractionError {
    InvalidUrl,
    BlockedUrl,
    RobotsDisallowed,
    LoginRequired,
    PageNotFound,
    HttpError,
    UnsupportedContent,
    TooLarge,
    Timeout,

    /** The site didn't answer or its name doesn't resolve. */
    Unreachable,
    RateLimited,
    NothingFound,

    /** The image could not be read (corrupt, unsupported format or too large). */
    UnreadableImage,

    /** Automatic reading isn't turned on for this kind of source; facts are entered by hand. */
    Unavailable,
    Internal,
}

data class Extraction(
    val status: ExtractionStatus,
    val attempt: Int,
    val error: ExtractionError?,
    val updatedAt: Instant?,
) {
    /** Retrying is bounded, and allowed once the backend finished or seems stuck. */
    fun canRetry(now: Instant): Boolean =
        attempt < MAX_ATTEMPT &&
            when (status) {
                ExtractionStatus.Failed, ExtractionStatus.Partial -> {
                    true
                }

                ExtractionStatus.Processing, ExtractionStatus.Pending -> {
                    updatedAt?.let { now - it >= STUCK_AFTER } ==
                        true
                }

                ExtractionStatus.Done -> {
                    false
                }
            }

    val isRunning: Boolean get() = status == ExtractionStatus.Pending || status == ExtractionStatus.Processing

    companion object {
        /** Must match firebase/firestore.rules. */
        const val MAX_ATTEMPT = 3
        val STUCK_AFTER = 2.minutes
    }
}

data class Listing(
    val id: String,
    val searchId: String,
    val source: ListingSource,
    val extraction: Extraction,
    val facts: ListingFacts,
    /** Fields filled automatically, and from where. */
    val provenance: Map<FactField, FactSource>,
    /** Fields a person set or corrected; extraction never overwrites them. */
    val edited: Set<FactField>,
    /** False until someone reviewed and saved the captured facts. */
    val reviewed: Boolean,
    val createdAt: Instant?,
    val updatedAt: Instant?,
    /** The member who last saved the facts; null until someone does. */
    val updatedBy: String? = null,
    /** Shared by the Search (issue #11). */
    val status: ListingStatus = ListingStatus.New,
    val statusUpdatedBy: String? = null,
    val statusUpdatedAt: Instant? = null,
) {
    /** An automatic value nobody has confirmed or corrected yet. */
    fun sourceOf(field: FactField): FactSource? = provenance[field]?.takeIf { field !in edited }

    /**
     * Any member can edit a listing, but only whoever added it or the Search owner can delete it, for
     * everyone (must match firebase/firestore.rules).
     */
    fun canBeDeletedBy(
        uid: String,
        searchOwnerId: String?,
    ): Boolean = source.capturedBy == uid || searchOwnerId == uid
}

/** A Search's listings, newest first, and whether they come only from this device's cache (offline). */
data class ListingFeed(
    val listings: List<Listing>,
    val fromCache: Boolean = false,
)

interface ListingRepository {
    /** Listings of a Search, newest first. Fails with [com.gusgol.homing.core.domain.DataException]. */
    fun listings(searchId: String): Flow<ListingFeed>

    /** One listing, or null if it does not exist or the caller is not a member. */
    fun listing(
        searchId: String,
        listingId: String,
    ): Flow<Listing?>

    /**
     * Saves a URL as a new listing right away, so the original is kept whatever happens next; the backend
     * then extracts its facts. Returns the listing id.
     */
    suspend fun captureUrl(
        searchId: String,
        user: AuthUser,
        url: CapturedUrl,
    ): Outcome<String>

    /**
     * Saves reviewed facts as [editorId]; [edited] marks the fields a person set, which extraction never
     * overwrites.
     */
    suspend fun saveFacts(
        searchId: String,
        listingId: String,
        facts: ListingFacts,
        edited: Set<FactField>,
        editorId: String,
    ): Outcome<Unit>

    /**
     * Uploads a screenshot or photo (already compressed, see [CapturedImage]) and saves it as a new
     * listing; the backend then reads it. Needs a connection: the upload is not queued offline.
     */
    suspend fun captureImage(
        searchId: String,
        user: AuthUser,
        image: CapturedImage,
    ): Outcome<String>

    /** The original image of an image listing, for display. */
    suspend fun sourceImage(listing: Listing): Outcome<ByteArray>

    /** Asks the backend to read the source again (see [Extraction.canRetry]). */
    suspend fun retryExtraction(listing: Listing): Outcome<Unit>

    /**
     * Deletes a listing for everyone in the Search (see [Listing.canBeDeletedBy]). The backend then
     * deletes its original image, ratings and comments (ADR 0007).
     */
    suspend fun delete(listing: Listing): Outcome<Unit>
}
