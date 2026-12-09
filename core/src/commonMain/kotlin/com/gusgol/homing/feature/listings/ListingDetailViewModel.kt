package com.gusgol.homing.feature.listings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.listing.EvaluationRepository
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingRepository
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.core.domain.search.MembershipRepository
import com.gusgol.homing.core.domain.search.SearchMember
import com.gusgol.homing.core.domain.search.SearchRepository
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.retryableState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

/** Who a person is, as the detail screen names them. */
sealed interface Person {
    data object You : Person

    data class Member(
        val name: String,
    ) : Person

    /** A former member, or a name not loaded yet. */
    data object Someone : Person
}

data class ListingDetail(
    val listing: Listing,
    val canDelete: Boolean,
    val addedBy: Person,
    /** Null until someone saved the facts. */
    val editedBy: Person?,
    /** Null until someone set the status. */
    val statusBy: Person? = null,
    val searchName: String? = null,
)

data class ListingDetailUiState(
    val confirmingDelete: Boolean = false,
    val deleting: Boolean = false,
    val deleted: Boolean = false,
    val retrying: Boolean = false,
    val error: DataError? = null,
    val deleteFailed: Boolean = false,
)

/** One listing as the shared source of truth: its facts, where they came from, and who changed them. */
class ListingDetailViewModel(
    private val searchId: String,
    private val listingId: String,
    private val userId: String,
    private val listings: ListingRepository,
    private val evaluations: EvaluationRepository,
    private val searches: SearchRepository,
    private val memberships: MembershipRepository,
    private val clock: Clock = Clock.System,
) : ViewModel() {
    private val retries = MutableStateFlow(0)

    private val sourceImageLoader = SourceImageLoader(viewModelScope, listings)
    val sourceImage: StateFlow<SourceImage> = sourceImageLoader.state

    /** Shared across detail and evaluation ViewModels so the screen opens one members listener. */
    @OptIn(ExperimentalCoroutinesApi::class)
    internal val members: Flow<List<SearchMember>> =
        retries
            .flatMapLatest {
                memberships.members(searchId).catch { emit(emptyList()) }.onStart { emit(emptyList()) }
            }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(0L), replay = 1)

    val detail: StateFlow<LoadState<ListingDetail?>> =
        retryableState(retries) {
            // The Search and its members only add permissions and names; the listing works without them.
            val owner = searches.search(searchId).catch { emit(null) }.onStart { emit(null) }
            combine(listings.listing(searchId, listingId), owner, members) { listing, search, people ->
                listing?.let {
                    ListingDetail(
                        listing = it,
                        canDelete = it.canBeDeletedBy(userId, search?.ownerId),
                        searchName = search?.name,
                        addedBy = person(it.source.capturedBy, userId, people),
                        editedBy = it.updatedBy?.let { uid -> person(uid, userId, people) },
                        statusBy = it.statusUpdatedBy?.let { uid -> person(uid, userId, people) },
                    )
                }
            }.onEach { loaded -> loaded?.let { sourceImageLoader.loadOnce(it.listing) } }
        }

    private val mutableState = MutableStateFlow(ListingDetailUiState())
    val state: StateFlow<ListingDetailUiState> = mutableState.asStateFlow()

    fun now(): Instant = clock.now()

    fun retryLoading() = retries.update { it + 1 }

    fun loadSourceImage() {
        current()?.let { sourceImageLoader.load(it.listing) }
    }

    fun retryExtraction() {
        val listing = current()?.listing ?: return
        if (mutableState.value.retrying) return
        mutableState.update { it.copy(retrying = true, error = null) }
        viewModelScope.launch {
            val result = listings.retryExtraction(listing)
            mutableState.update { it.copy(retrying = false, error = (result as? Outcome.Failure)?.error) }
        }
    }

    /** Changes the shared status for everyone in the Search; the last change wins. */
    fun setStatus(status: ListingStatus) {
        val listing = current()?.listing ?: return
        if (listing.status == status) return
        viewModelScope.launch {
            val result = evaluations.setStatus(listing, status, userId)
            mutableState.update { it.copy(error = (result as? Outcome.Failure)?.error) }
        }
    }

    fun askToDelete() {
        if (current()?.canDelete == true) mutableState.update { it.copy(confirmingDelete = true, deleteFailed = false) }
    }

    fun cancelDelete() = mutableState.update { it.copy(confirmingDelete = false) }

    fun delete() {
        val detail = current() ?: return
        if (!detail.canDelete || mutableState.value.deleting) return
        mutableState.update { it.copy(confirmingDelete = false, deleting = true, error = null, deleteFailed = false) }
        viewModelScope.launch {
            when (val result = listings.delete(detail.listing)) {
                is Outcome.Success -> {
                    mutableState.update { it.copy(deleting = false, deleted = true) }
                }

                is Outcome.Failure -> {
                    mutableState.update { it.copy(deleting = false, deleteFailed = true, error = result.error) }
                }
            }
        }
    }

    private fun current(): ListingDetail? = (detail.value as? LoadState.Ready)?.value
}

/** Names [uid] as seen by [userId]: "you", a member's name, or "someone" (former member, or name not loaded). */
internal fun person(
    uid: String,
    userId: String,
    members: List<SearchMember>,
): Person =
    if (uid == userId) {
        Person.You
    } else {
        members
            .firstOrNull { it.uid == uid }
            ?.displayName
            ?.takeIf { it.isNotBlank() }
            ?.let(Person::Member)
            ?: Person.Someone
    }
