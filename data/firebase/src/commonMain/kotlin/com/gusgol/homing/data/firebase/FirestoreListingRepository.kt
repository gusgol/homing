package com.gusgol.homing.data.firebase

import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.DataException
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.listing.CapturedImage
import com.gusgol.homing.core.domain.listing.CapturedUrl
import com.gusgol.homing.core.domain.listing.Extraction
import com.gusgol.homing.core.domain.listing.ExtractionError
import com.gusgol.homing.core.domain.listing.ExtractionStatus
import com.gusgol.homing.core.domain.listing.FactField
import com.gusgol.homing.core.domain.listing.FactSource
import com.gusgol.homing.core.domain.listing.GeoPoint
import com.gusgol.homing.core.domain.listing.IptuPeriod
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingFacts
import com.gusgol.homing.core.domain.listing.ListingFeed
import com.gusgol.homing.core.domain.listing.ListingRepository
import com.gusgol.homing.core.domain.listing.ListingSource
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.core.domain.listing.ListingType
import com.gusgol.homing.core.domain.listing.Money
import com.gusgol.homing.core.domain.listing.SourceType
import dev.gitlive.firebase.firestore.BaseTimestamp
import dev.gitlive.firebase.firestore.Direction
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.ServerTimestampBehavior
import dev.gitlive.firebase.firestore.Timestamp
import dev.gitlive.firebase.storage.FirebaseStorage
import dev.gitlive.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.seconds

/** `searches/{searchId}/listings/{listingId}`. Shape and rules: ADR 0005 and firebase/firestore.rules. */
fun firestoreListingRepository(): ListingRepository =
    FirestoreListingRepository({ FirebaseBackend.firestore }, { FirebaseBackend.storage })

internal class FirestoreListingRepository(
    private val firestoreProvider: () -> FirebaseFirestore,
    private val storageProvider: () -> FirebaseStorage,
) : ListingRepository {
    private fun collection(searchId: String) =
        firestoreProvider().collection("searches").document(searchId).collection(LISTINGS)

    // Metadata changes too, so the feed says when it is back in sync after being offline.
    override fun listings(searchId: String): Flow<ListingFeed> =
        collection(searchId)
            .orderBy("createdAt", Direction.DESCENDING)
            .snapshots(includeMetadataChanges = true)
            .map { snapshot ->
                ListingFeed(
                    snapshot.documents.map { it.toListing(searchId) },
                    fromCache = snapshot.metadata.isFromCache,
                )
            }.catch { throw DataException(it.toDataError(), it) }

    override fun listing(
        searchId: String,
        listingId: String,
    ): Flow<Listing?> =
        collection(searchId)
            .document(listingId)
            .snapshots
            .map { if (it.exists) it.toListing(searchId) else null }
            .catch { error ->
                if (error.toDataError() ==
                    DataError.PermissionDenied
                ) {
                    emit(null)
                } else {
                    throw DataException(error.toDataError(), error)
                }
            }

    override suspend fun captureUrl(
        searchId: String,
        user: AuthUser,
        url: CapturedUrl,
    ): Outcome<String> {
        val id = newDocumentId()
        val capture =
            NewListing(
                source = NewSource(url = url.url, host = url.host, capturedBy = user.uid),
                createdBy = user.uid,
            )
        // Optimistic: the capture is in the local cache at once and syncs when online.
        return firestoreWrite({ collection(searchId).document(id).set(NewListing.serializer(), capture) }) { id }
    }

    /**
     * Uploads first (Storage Rules check membership), then creates the listing that points at the image,
     * so a listing never references a missing image. An upload whose listing write then fails leaves an
     * orphan file, cleaned up by the backend's retention job (ADR 0006).
     */
    override suspend fun captureImage(
        searchId: String,
        user: AuthUser,
        image: CapturedImage,
    ): Outcome<String> {
        val id = newDocumentId()
        val path = imagePath(searchId, id)
        val uploaded =
            storageCall(UPLOAD_TIMEOUT) {
                storageProvider()
                    .reference(path)
                    .putData(image.bytes.toStorageData(), storageMetadata { contentType = image.contentType })
            }
        if (uploaded is Outcome.Failure) return uploaded
        val capture =
            NewImageListing(
                source = NewImageSource(imagePath = path, capturedBy = user.uid),
                createdBy = user.uid,
            )
        return firestoreWrite(
            { collection(searchId).document(id).set(NewImageListing.serializer(), capture) },
            requireAck = true,
        ) { id }
    }

    override suspend fun sourceImage(listing: Listing): Outcome<ByteArray> {
        val path = listing.source.imagePath ?: return Outcome.Failure(DataError.NotFound)
        return storageCall(DOWNLOAD_TIMEOUT) {
            storageProvider().reference(path).getData(CapturedImage.MAX_BYTES.toLong()).toByteArray()
        }
    }

    private suspend fun <T> storageCall(
        timeout: kotlin.time.Duration,
        block: suspend () -> T,
    ): Outcome<T> =
        try {
            Outcome.Success(withTimeout(timeout) { block() })
        } catch (e: TimeoutCancellationException) {
            Outcome.Failure(DataError.Offline)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Outcome.Failure(e.toStorageDataError())
        }

    override suspend fun saveFacts(
        searchId: String,
        listingId: String,
        facts: ListingFacts,
        edited: Set<FactField>,
        editorId: String,
    ): Outcome<Unit> =
        firestoreWrite({
            collection(searchId)
                .document(listingId)
                .update(
                    FactsEdit.serializer(),
                    FactsEdit(facts.toFields(), edited.map { it.key }.sorted(), updatedBy = editorId),
                )
        }) {}

    // Optimistic like other edits: offline, the listing disappears at once and the delete syncs later.
    override suspend fun delete(listing: Listing): Outcome<Unit> =
        firestoreWrite({ collection(listing.searchId).document(listing.id).delete() }) {}

    override suspend fun retryExtraction(listing: Listing): Outcome<Unit> =
        firestoreWrite(
            {
                collection(listing.searchId)
                    .document(listing.id)
                    .update(Retry.serializer(), Retry(RetryExtraction(attempt = listing.extraction.attempt + 1)))
            },
            requireAck = true,
        ) {}

    @Serializable
    internal data class MoneyFields(
        val amountMinor: Long = 0,
        val currency: String = Money.BRL,
    )

    @Serializable
    internal data class LocationFields(
        val latitude: Double = 0.0,
        val longitude: Double = 0.0,
    )

    @Serializable
    internal data class FactsFields(
        val title: String? = null,
        val description: String? = null,
        val listingType: String? = null,
        val price: MoneyFields? = null,
        val condoFee: MoneyFields? = null,
        val iptu: MoneyFields? = null,
        val iptuPeriod: String? = null,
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
        val location: LocationFields? = null,
    )

    @Serializable
    internal data class SourceFields(
        val type: String = TYPE_URL,
        val url: String? = null,
        val host: String? = null,
        val imagePath: String? = null,
        val capturedBy: String = "",
        val capturedAt: Timestamp? = null,
    )

    @Serializable
    internal data class ExtractionFields(
        val status: String = STATUS_PENDING,
        val attempt: Int = 0,
        val error: String? = null,
        val updatedAt: Timestamp? = null,
    )

    @Serializable
    internal data class ListingFields(
        val source: SourceFields = SourceFields(),
        val extraction: ExtractionFields = ExtractionFields(),
        val facts: FactsFields = FactsFields(),
        val provenance: Map<String, String> = emptyMap(),
        val edited: List<String> = emptyList(),
        val reviewed: Boolean = false,
        val createdBy: String = "",
        val createdAt: Timestamp? = null,
        val updatedAt: Timestamp? = null,
        val updatedBy: String? = null,
        val status: String? = null,
        val statusUpdatedBy: String? = null,
        val statusUpdatedAt: Timestamp? = null,
    )

    @Serializable
    internal data class NewSource(
        val type: String = TYPE_URL,
        val url: String,
        val host: String,
        val capturedBy: String,
        val capturedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class NewImageSource(
        val type: String = TYPE_IMAGE,
        val imagePath: String,
        val capturedBy: String,
        val capturedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class NewImageListing(
        val source: NewImageSource,
        val extraction: NewExtraction = NewExtraction(),
        val facts: Map<String, String> = emptyMap(),
        val provenance: Map<String, String> = emptyMap(),
        val edited: List<String> = emptyList(),
        val reviewed: Boolean = false,
        val createdBy: String,
        val createdAt: BaseTimestamp = Timestamp.ServerTimestamp,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class NewExtraction(
        val status: String = STATUS_PENDING,
        val attempt: Int = 0,
        val error: String? = null,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class NewListing(
        val source: NewSource,
        val extraction: NewExtraction = NewExtraction(),
        val facts: Map<String, String> = emptyMap(),
        val provenance: Map<String, String> = emptyMap(),
        val edited: List<String> = emptyList(),
        val reviewed: Boolean = false,
        val createdBy: String,
        val createdAt: BaseTimestamp = Timestamp.ServerTimestamp,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class FactsEdit(
        val facts: FactsFields,
        val edited: List<String>,
        val reviewed: Boolean = true,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
        val updatedBy: String,
    )

    @Serializable
    internal data class RetryExtraction(
        val status: String = STATUS_PENDING,
        val attempt: Int,
        val error: String? = null,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class Retry(
        val extraction: RetryExtraction,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    internal companion object {
        const val LISTINGS = "listings"
        const val TYPE_URL = "url"
        const val TYPE_IMAGE = "image"
        val UPLOAD_TIMEOUT = 60.seconds
        val DOWNLOAD_TIMEOUT = 30.seconds

        /** Must match firebase/storage.rules and functions/src/image.ts. */
        fun imagePath(
            searchId: String,
            listingId: String,
        ) = "searches/$searchId/listings/$listingId/source/original.jpg"

        const val STATUS_PENDING = "pending"
    }
}

internal fun DocumentSnapshot.toListing(searchId: String): Listing {
    val fields = data(FirestoreListingRepository.ListingFields.serializer(), ServerTimestampBehavior.ESTIMATE)
    return fields.toListing(id, searchId)
}

internal fun FirestoreListingRepository.ListingFields.toListing(
    id: String,
    searchId: String,
): Listing =
    Listing(
        id = id,
        searchId = searchId,
        source =
            ListingSource(
                type = if (source.type == "image") SourceType.Image else SourceType.Url,
                url = source.url,
                host = source.host,
                imagePath = source.imagePath,
                capturedBy = source.capturedBy,
                capturedAt = source.capturedAt?.toInstant(),
            ),
        extraction =
            Extraction(
                status = extractionStatus(extraction.status),
                attempt = extraction.attempt,
                error = extraction.error?.let(::extractionError),
                updatedAt = extraction.updatedAt?.toInstant(),
            ),
        facts = facts.toFacts(),
        provenance =
            provenance
                .mapNotNull { (key, value) -> FactField.fromKey(key)?.let { it to factSource(value) } }
                .filter { it.second != null }
                .associate { it.first to it.second!! },
        edited = edited.mapNotNull(FactField::fromKey).toSet(),
        reviewed = reviewed,
        createdAt = createdAt?.toInstant(),
        updatedAt = updatedAt?.toInstant(),
        updatedBy = updatedBy,
        status = ListingStatus.fromKey(status),
        statusUpdatedBy = statusUpdatedBy,
        statusUpdatedAt = statusUpdatedAt?.toInstant(),
    )

internal fun FirestoreListingRepository.FactsFields.toFacts(): ListingFacts =
    ListingFacts(
        title = title,
        description = description,
        listingType =
            when (listingType) {
                "sale" -> ListingType.Sale
                "rent" -> ListingType.Rent
                else -> null
            },
        price = price?.toMoney(),
        condoFee = condoFee?.toMoney(),
        iptu = iptu?.toMoney(),
        iptuPeriod =
            when (iptuPeriod) {
                "monthly" -> IptuPeriod.Monthly
                "yearly" -> IptuPeriod.Yearly
                else -> null
            },
        areaM2 = areaM2,
        bedrooms = bedrooms,
        suites = suites,
        bathrooms = bathrooms,
        parkingSpaces = parkingSpaces,
        address = address,
        neighborhood = neighborhood,
        city = city,
        state = state,
        imageUrls = imageUrls,
        location = location?.let { GeoPoint(it.latitude, it.longitude) },
    )

internal fun ListingFacts.toFields(): FirestoreListingRepository.FactsFields =
    FirestoreListingRepository.FactsFields(
        title = title,
        description = description,
        listingType =
            when (listingType) {
                ListingType.Sale -> "sale"
                ListingType.Rent -> "rent"
                null -> null
            },
        price = price?.toFields(),
        condoFee = condoFee?.toFields(),
        iptu = iptu?.toFields(),
        iptuPeriod =
            when (iptuPeriod) {
                IptuPeriod.Monthly -> "monthly"
                IptuPeriod.Yearly -> "yearly"
                null -> null
            },
        areaM2 = areaM2,
        bedrooms = bedrooms,
        suites = suites,
        bathrooms = bathrooms,
        parkingSpaces = parkingSpaces,
        address = address,
        neighborhood = neighborhood,
        city = city,
        state = state,
        imageUrls = imageUrls,
        location = location?.let { FirestoreListingRepository.LocationFields(it.latitude, it.longitude) },
    )

private fun FirestoreListingRepository.MoneyFields.toMoney() = Money(amountMinor, currency)

private fun Money.toFields() = FirestoreListingRepository.MoneyFields(amountMinor, currency)

internal fun extractionStatus(value: String): ExtractionStatus =
    when (value) {
        "processing" -> ExtractionStatus.Processing
        "done" -> ExtractionStatus.Done
        "partial" -> ExtractionStatus.Partial
        "failed" -> ExtractionStatus.Failed
        else -> ExtractionStatus.Pending
    }

/** The backend's error codes (functions/src/errors.ts). Unknown codes become [ExtractionError.Internal]. */
internal fun extractionError(code: String): ExtractionError =
    when (code) {
        "invalid_url" -> ExtractionError.InvalidUrl
        "blocked_url" -> ExtractionError.BlockedUrl
        "robots_disallowed" -> ExtractionError.RobotsDisallowed
        "login_required" -> ExtractionError.LoginRequired
        "page_not_found" -> ExtractionError.PageNotFound
        "http_error" -> ExtractionError.HttpError
        "unsupported_content" -> ExtractionError.UnsupportedContent
        "too_large" -> ExtractionError.TooLarge
        "timeout" -> ExtractionError.Timeout
        "unreachable" -> ExtractionError.Unreachable
        "rate_limited" -> ExtractionError.RateLimited
        "nothing_found" -> ExtractionError.NothingFound
        "unreadable_image" -> ExtractionError.UnreadableImage
        "unavailable" -> ExtractionError.Unavailable
        else -> ExtractionError.Internal
    }

internal fun factSource(value: String): FactSource? =
    when (value) {
        "structured" -> FactSource.Structured
        "metadata" -> FactSource.Metadata
        "text" -> FactSource.Text
        "ai" -> FactSource.Ai
        else -> null
    }
