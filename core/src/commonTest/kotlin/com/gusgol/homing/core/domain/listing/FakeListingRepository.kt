package com.gusgol.homing.core.domain.listing

import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

/** In-memory listings; captures start pending like the real adapter. */
class FakeListingRepository : ListingRepository {
    private val store = MutableStateFlow<Map<String, Listing>>(emptyMap())
    private var nextId = 1

    var writeError: DataError? = null
    val captured = mutableListOf<Pair<String, CapturedUrl>>()
    val savedEdits = mutableListOf<Set<FactField>>()
    var retries = 0

    fun seed(vararg listings: Listing) {
        store.value = store.value + listings.associateBy { it.id }
    }

    fun update(
        id: String,
        change: (Listing) -> Listing,
    ) {
        store.value = store.value + (id to change(store.value.getValue(id)))
    }

    /** Simulates reading from the device cache only (offline). */
    val fromCache = MutableStateFlow(false)

    override fun listings(searchId: String): Flow<ListingFeed> =
        combine(store, fromCache) { all, cached ->
            ListingFeed(all.values.filter { it.searchId == searchId }.sortedByDescending { it.createdAt }, cached)
        }

    override fun listing(
        searchId: String,
        listingId: String,
    ): Flow<Listing?> = store.map { it[listingId]?.takeIf { listing -> listing.searchId == searchId } }

    override suspend fun captureUrl(
        searchId: String,
        user: AuthUser,
        url: CapturedUrl,
    ): Outcome<String> {
        writeError?.let { return Outcome.Failure(it) }
        val id = "l${nextId++}"
        captured += searchId to url
        seed(listing(id, searchId, url = url.url, capturedBy = user.uid))
        return Outcome.Success(id)
    }

    val images = mutableMapOf<String, ByteArray>()

    /** When set, uploads fail with this error (e.g. offline) and nothing is saved. */
    var uploadError: DataError? = null

    override suspend fun captureImage(
        searchId: String,
        user: AuthUser,
        image: CapturedImage,
    ): Outcome<String> {
        uploadError?.let { return Outcome.Failure(it) }
        writeError?.let { return Outcome.Failure(it) }
        val id = "l${nextId++}"
        val path = "searches/$searchId/listings/$id/source/original.jpg"
        images[path] = image.bytes
        val base = listing(id, searchId, capturedBy = user.uid)
        seed(base.copy(source = base.source.copy(type = SourceType.Image, url = null, host = null, imagePath = path)))
        return Outcome.Success(id)
    }

    override suspend fun sourceImage(listing: Listing): Outcome<ByteArray> =
        images[listing.source.imagePath]?.let { Outcome.Success(it) } ?: Outcome.Failure(DataError.NotFound)

    override suspend fun saveFacts(
        searchId: String,
        listingId: String,
        facts: ListingFacts,
        edited: Set<FactField>,
        editorId: String,
    ): Outcome<Unit> {
        writeError?.let { return Outcome.Failure(it) }
        savedEdits += edited
        update(listingId) { it.copy(facts = facts, edited = edited, reviewed = true, updatedBy = editorId) }
        return Outcome.Success(Unit)
    }

    val deleted = mutableListOf<String>()

    override suspend fun delete(listing: Listing): Outcome<Unit> {
        writeError?.let { return Outcome.Failure(it) }
        deleted += listing.id
        store.value = store.value - listing.id
        return Outcome.Success(Unit)
    }

    override suspend fun retryExtraction(listing: Listing): Outcome<Unit> {
        writeError?.let { return Outcome.Failure(it) }
        retries++
        update(listing.id) {
            it.copy(
                extraction =
                    it.extraction.copy(
                        status = ExtractionStatus.Pending,
                        attempt =
                            it.extraction.attempt + 1,
                    ),
            )
        }
        return Outcome.Success(Unit)
    }
}

fun listing(
    id: String,
    searchId: String = "s1",
    url: String = "https://imoveis.example.test/apto/1",
    capturedBy: String = "alice",
    facts: ListingFacts = ListingFacts(),
    extraction: Extraction = Extraction(ExtractionStatus.Pending, 1, null, Instant.fromEpochSeconds(0)),
    provenance: Map<FactField, FactSource> = emptyMap(),
    edited: Set<FactField> = emptySet(),
) = Listing(
    id = id,
    searchId = searchId,
    source =
        ListingSource(
            type = SourceType.Url,
            url = url,
            host = url.substringAfter("://").substringBefore('/'),
            capturedBy = capturedBy,
            capturedAt = null,
        ),
    extraction = extraction,
    facts = facts,
    provenance = provenance,
    edited = edited,
    reviewed = false,
    createdAt = Instant.fromEpochSeconds(0),
    updatedAt = null,
)
