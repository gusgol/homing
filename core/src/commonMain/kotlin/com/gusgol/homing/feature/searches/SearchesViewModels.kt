package com.gusgol.homing.feature.searches

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.DataException
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.listing.EvaluationRepository
import com.gusgol.homing.core.domain.listing.ListingFeed
import com.gusgol.homing.core.domain.listing.ListingFilter
import com.gusgol.homing.core.domain.listing.ListingRepository
import com.gusgol.homing.core.domain.listing.ListingSort
import com.gusgol.homing.core.domain.listing.filterListings
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.core.domain.search.SearchRepository
import com.gusgol.homing.core.domain.search.SearchValidation
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.retryableState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.seconds

/** B1 "Suas buscas": the Searches the signed-in user belongs to. */
class SearchesViewModel(
    val user: AuthUser,
    repository: SearchRepository,
) : ViewModel() {
    private val retries = MutableStateFlow(0)
    val state: StateFlow<LoadState<List<Search>>> = retryableState(retries) { repository.searchesFor(user.uid) }

    fun retry() = retries.update { it + 1 }
}

enum class WorkspaceMode { List, Map }

data class WorkspaceViewState(
    val mode: WorkspaceMode = WorkspaceMode.List,
    val selectedPin: String? = null,
)

/** A Search workspace. Missing (deleted, or access removed) is shown as its own state. */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchWorkspaceViewModel(
    searchId: String,
    repository: SearchRepository,
    listingRepository: ListingRepository,
    evaluations: EvaluationRepository? = null,
    userId: String = "",
) : ViewModel() {
    private val retries = MutableStateFlow(0)
    private val mutableFilter = MutableStateFlow(ListingFilter())
    val filter: StateFlow<ListingFilter> = mutableFilter.asStateFlow()
    private val mutableCities = MutableStateFlow(emptyList<String>())
    internal val cities: StateFlow<List<String>> = mutableCities.asStateFlow()
    val state: StateFlow<LoadState<Search?>> = retryableState(retries) { repository.search(searchId) }

    /**
     * The Search's listings, newest first, live. Being offline is only reported after [OFFLINE_GRACE], so
     * the brief cache-first moment of every load doesn't flash a banner. When sorting by rating, each
     * listing's personal rating listener is diffed by listing ID so offline grace updates, listing edits,
     * and non-sort filter changes never tear down or recreate active listeners.
     */
    val listings: StateFlow<LoadState<ListingFeed>> =
        retryableState(retries) {
            channelFlow {
                val mutex = Mutex()
                var latestFeed: ListingFeed? = null
                var latestFilter = mutableFilter.value
                var offlineGraceJob: Job? = null
                val ratings = mutableMapOf<String, Int>()
                val loadedRatingIds = mutableSetOf<String>()
                val ratingJobs = mutableMapOf<String, Job>()

                fun snapshotLocked(): ListingFeed? {
                    val feed = latestFeed ?: return null
                    if (latestFilter.sort == ListingSort.Rating && evaluations != null && feed.listings.isNotEmpty()) {
                        val ids = feed.listings.map { it.id }
                        if (!loadedRatingIds.containsAll(ids)) return null
                        return feed.copy(listings = filterListings(feed.listings, latestFilter, ratings.toMap()))
                    }
                    return feed.copy(listings = filterListings(feed.listings, latestFilter, emptyMap()))
                }

                fun syncRatingJobsLocked() {
                    val feed = latestFeed
                    val wanted =
                        if (latestFilter.sort == ListingSort.Rating && evaluations != null && feed != null) {
                            feed.listings.map { it.id }.toSet()
                        } else {
                            emptySet()
                        }
                    val removed = ratingJobs.keys - wanted
                    for (id in removed) {
                        ratingJobs.remove(id)?.cancel()
                        ratings.remove(id)
                        loadedRatingIds.remove(id)
                    }
                    if (evaluations == null) return
                    val added = wanted - ratingJobs.keys
                    for (id in added) {
                        ratingJobs[id] =
                            launch {
                                evaluations.myRating(searchId, id, userId).collect { stars ->
                                    val emission =
                                        mutex.withLock {
                                            if (id !in ratingJobs) return@withLock null
                                            if (stars == null) ratings.remove(id) else ratings[id] = stars
                                            loadedRatingIds.add(id)
                                            snapshotLocked()
                                        }
                                    if (emission != null) send(emission)
                                }
                            }
                    }
                }

                launch {
                    mutableFilter.collect { filter ->
                        val emission =
                            mutex.withLock {
                                latestFilter = filter
                                syncRatingJobsLocked()
                                snapshotLocked()
                            }
                        if (emission != null) send(emission)
                    }
                }

                launch {
                    listingRepository.listings(searchId).collect { feed ->
                        mutableCities.value =
                            feed.listings
                                .mapNotNull {
                                    it.facts.city
                                        ?.trim()
                                        ?.takeIf(String::isNotEmpty)
                                }.distinctBy { it.lowercase() }
                                .sortedBy { it.lowercase() }
                        val immediate =
                            mutex.withLock {
                                offlineGraceJob?.cancel()
                                offlineGraceJob = null
                                latestFeed = if (feed.fromCache) feed.copy(fromCache = false) else feed
                                syncRatingJobsLocked()
                                if (feed.fromCache) {
                                    offlineGraceJob =
                                        launch {
                                            delay(OFFLINE_GRACE)
                                            val delayed =
                                                mutex.withLock {
                                                    latestFeed = feed
                                                    snapshotLocked()
                                                }
                                            if (delayed != null) send(delayed)
                                        }
                                }
                                snapshotLocked()
                            }
                        if (immediate != null) send(immediate)
                    }
                }
            }
        }

    private val mutableView = MutableStateFlow(WorkspaceViewState())

    /** List or map, and the selected map marker; kept here so switching never loses the Search context. */
    val view: StateFlow<WorkspaceViewState> = mutableView.asStateFlow()

    fun retry() = retries.update { it + 1 }

    fun setFilter(filter: ListingFilter) {
        mutableFilter.value = filter
        selectPin(null)
    }

    fun show(mode: WorkspaceMode) = mutableView.update { it.copy(mode = mode) }

    /** Selects a map marker by its [com.gusgol.homing.core.domain.listing.MapPin.key]; null closes the preview. */
    fun selectPin(key: String?) = mutableView.update { it.copy(selectedPin = key) }

    companion object {
        val OFFLINE_GRACE = 2.seconds
    }
}

data class SearchEditorUiState(
    val isNew: Boolean,
    /** Editing waits for the stored values before showing the form. */
    val loading: Boolean,
    val nameError: FieldError? = null,
    val descriptionError: FieldError? = null,
    val submitting: Boolean = false,
    val error: DataError? = null,
    /** Set once saved: the new Search id when creating, the same id when editing. */
    val savedSearchId: String? = null,
    /** The Search to edit no longer exists or is no longer shared with the user. */
    val missing: Boolean = false,
)

/** Create a Search (searchId == null) or edit its name and description. */
class SearchEditorViewModel(
    private val user: AuthUser,
    private val repository: SearchRepository,
    private val searchId: String?,
) : ViewModel() {
    val name = TextFieldState()
    val description = TextFieldState()
    private val mutableState =
        MutableStateFlow(SearchEditorUiState(isNew = searchId == null, loading = searchId != null))
    val state: StateFlow<SearchEditorUiState> = mutableState.asStateFlow()

    init {
        if (searchId != null) load(searchId)
    }

    private fun load(id: String) {
        viewModelScope.launch {
            try {
                val search = repository.search(id).first()
                if (search == null) {
                    mutableState.update { it.copy(loading = false, missing = true) }
                } else {
                    name.setTextAndPlaceCursorAtEnd(search.name)
                    description.setTextAndPlaceCursorAtEnd(search.description.orEmpty())
                    mutableState.update { it.copy(loading = false) }
                }
            } catch (e: DataException) {
                mutableState.update { it.copy(loading = false, error = e.error) }
            }
        }
    }

    fun onNameEdited() = mutableState.update { it.copy(nameError = null, error = null) }

    fun onDescriptionEdited() = mutableState.update { it.copy(descriptionError = null, error = null) }

    fun submit() {
        val current = mutableState.value
        if (current.submitting || current.loading || current.savedSearchId != null) return
        val nameText = name.text.toString()
        val descriptionText = description.text.toString()
        val nameError = SearchValidation.name(nameText)
        val descriptionError = SearchValidation.description(descriptionText)
        if (nameError != null || descriptionError != null) {
            mutableState.update { it.copy(nameError = nameError, descriptionError = descriptionError) }
            return
        }
        val draft = SearchValidation.draft(nameText, descriptionText)
        mutableState.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            val outcome =
                if (searchId == null) {
                    repository.create(user, draft)
                } else {
                    when (val updated = repository.update(searchId, draft)) {
                        is Outcome.Success -> Outcome.Success(searchId)
                        is Outcome.Failure -> updated
                    }
                }
            mutableState.update {
                when (outcome) {
                    is Outcome.Success -> it.copy(submitting = false, savedSearchId = outcome.value)
                    is Outcome.Failure -> it.copy(submitting = false, error = outcome.error)
                }
            }
        }
    }
}
