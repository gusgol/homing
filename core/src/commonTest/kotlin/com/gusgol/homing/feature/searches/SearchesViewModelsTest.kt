package com.gusgol.homing.feature.searches

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.alice
import com.gusgol.homing.core.domain.listing.Comment
import com.gusgol.homing.core.domain.listing.EvaluationRepository
import com.gusgol.homing.core.domain.listing.FakeListingRepository
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingFacts
import com.gusgol.homing.core.domain.listing.ListingFeed
import com.gusgol.homing.core.domain.listing.ListingFilter
import com.gusgol.homing.core.domain.listing.ListingSort
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.core.domain.listing.Rating
import com.gusgol.homing.core.domain.listing.listing
import com.gusgol.homing.core.domain.search.FakeSearchRepository
import com.gusgol.homing.core.domain.search.search
import com.gusgol.homing.ui.LoadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SearchesViewModelsTest {
    @Test
    fun ratingSortUsesOnlyCurrentMemberAndRespondsToUpdates() =
        runTest(dispatcher) {
            val listings = FakeListingRepository()
            listings.seed(listing("a"), listing("b"), listing("unrated"))
            val evaluations = RatingFake()
            evaluations.values.value =
                mapOf(
                    "a" to listOf(Rating("alice", 2, null), Rating("bob", 5, null)),
                    "b" to listOf(Rating("alice", 5, null), Rating("bob", 1, null)),
                )
            val vm = SearchWorkspaceViewModel("s1", repository, listings, evaluations, "alice")
            vm.listings.launchIn(backgroundScope)
            vm.setFilter(ListingFilter(sort = ListingSort.Rating))
            advanceUntilIdle()
            assertEquals(listOf("b", "a", "unrated"), ready(vm).listings.map { it.id })
            evaluations.values.value =
                mapOf(
                    "a" to listOf(Rating("alice", 5, null)),
                    "b" to listOf(Rating("bob", 5, null)),
                )
            advanceUntilIdle()
            assertEquals("a", ready(vm).listings.first().id)
        }

    @Test
    fun ratingSortKeepsListenersStableAcrossOfflineGraceEditsAndFilters() =
        runTest(dispatcher) {
            val listings = FakeListingRepository()
            listings.fromCache.value = true
            listings.seed(
                listing("a", facts = ListingFacts(title = "A", bedrooms = 2)),
                listing("b", facts = ListingFacts(title = "B", bedrooms = 3)),
            )
            val evaluations = RatingFake()
            evaluations.values.value =
                mapOf(
                    "a" to listOf(Rating("alice", 2, null)),
                    "b" to listOf(Rating("alice", 5, null)),
                )
            val vm = SearchWorkspaceViewModel("s1", repository, listings, evaluations, "alice")
            vm.listings.launchIn(backgroundScope)
            vm.setFilter(ListingFilter(sort = ListingSort.Rating))
            runCurrent()
            assertEquals(mapOf("a" to 1, "b" to 1), evaluations.subscriptions)
            assertEquals(setOf("a", "b"), evaluations.active)

            // Offline grace emission does not recreate rating listeners.
            advanceTimeBy(SearchWorkspaceViewModel.OFFLINE_GRACE + 1.milliseconds)
            assertTrue(ready(vm).fromCache)
            assertEquals(mapOf("a" to 1, "b" to 1), evaluations.subscriptions)

            // Non-sort filter change and listing fact edits do not recreate rating listeners.
            vm.setFilter(ListingFilter(sort = ListingSort.Rating, bedrooms = 2))
            listings.update("a") { it.copy(facts = it.facts.copy(title = "A edited")) }
            advanceUntilIdle()
            assertEquals(mapOf("a" to 1, "b" to 1), evaluations.subscriptions)

            // Adding a new listing only subscribes to the new listing.
            listings.seed(listing("c", facts = ListingFacts(title = "C", bedrooms = 2)))
            advanceUntilIdle()
            assertEquals(mapOf("a" to 1, "b" to 1, "c" to 1), evaluations.subscriptions)
            assertEquals(setOf("a", "b", "c"), evaluations.active)

            // Leaving rating sort cancels all active rating listeners.
            vm.setFilter(ListingFilter(sort = ListingSort.Newest))
            advanceUntilIdle()
            assertTrue(evaluations.active.isEmpty())
        }

    private lateinit var dispatcher: TestDispatcher
    private val repository = FakeSearchRepository()

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.observe(flow: kotlinx.coroutines.flow.Flow<*>) = flow.launchIn(backgroundScope)

    @Test
    fun listsOnlyTheUsersSearchesNewestFirst() =
        runTest(dispatcher) {
            repository.seed(
                search("old", "alice", updatedAt = Instant.fromEpochSeconds(1)),
                search("new", "bob", "alice", updatedAt = Instant.fromEpochSeconds(2)),
                search("other", "carol"),
            )
            val vm = SearchesViewModel(alice, repository)
            observe(vm.state)
            advanceUntilIdle()

            val ready = assertIs<LoadState.Ready<List<com.gusgol.homing.core.domain.search.Search>>>(vm.state.value)
            assertEquals(listOf("new", "old"), ready.value.map { it.id })
        }

    @Test
    fun aFailedLoadCanBeRetried() =
        runTest(dispatcher) {
            repository.readError = DataError.Offline
            val vm = SearchesViewModel(alice, repository)
            observe(vm.state)
            advanceUntilIdle()
            assertEquals(LoadState.Failed(DataError.Offline), vm.state.value)

            repository.readError = null
            vm.retry()
            advanceUntilIdle()
            assertIs<LoadState.Ready<*>>(vm.state.value)
        }

    @Test
    fun createValidatesThenSavesAndReportsTheNewId() =
        runTest(dispatcher) {
            val vm = SearchEditorViewModel(alice, repository, searchId = null)
            vm.submit()
            advanceUntilIdle()
            assertEquals(FieldError.Required, vm.state.value.nameError)
            assertTrue(repository.writes.isEmpty())

            vm.name.setTextAndPlaceCursorAtEnd("  Next apartment ")
            vm.onNameEdited()
            assertNull(vm.state.value.nameError)
            vm.submit()
            advanceUntilIdle()

            assertEquals(listOf("create:Next apartment"), repository.writes)
            assertEquals("s1", vm.state.value.savedSearchId)
            assertTrue(vm.state.value.isNew)
        }

    @Test
    fun editLoadsStoredValuesAndSavesChanges() =
        runTest(dispatcher) {
            repository.seed(search("s9", "alice", name = "Old name"))
            val vm = SearchEditorViewModel(alice, repository, searchId = "s9")
            advanceUntilIdle()
            assertEquals("Old name", vm.name.text.toString())

            vm.name.setTextAndPlaceCursorAtEnd("New name")
            vm.description.setTextAndPlaceCursorAtEnd("Near the park")
            vm.submit()
            advanceUntilIdle()

            assertEquals("s9", vm.state.value.savedSearchId)
            assertEquals(listOf("update:s9:New name"), repository.writes)
        }

    @Test
    fun aFailedSaveKeepsTheFormAndShowsTheError() =
        runTest(dispatcher) {
            repository.writeError = DataError.PermissionDenied
            val vm = SearchEditorViewModel(alice, repository, searchId = null)
            vm.name.setTextAndPlaceCursorAtEnd("Beach house")
            vm.submit()
            advanceUntilIdle()

            assertEquals(DataError.PermissionDenied, vm.state.value.error)
            assertNull(vm.state.value.savedSearchId)
            assertEquals("Beach house", vm.name.text.toString())
        }

    @Test
    fun editingASearchThatIsGoneShowsMissing() =
        runTest(dispatcher) {
            val vm = SearchEditorViewModel(alice, repository, searchId = "gone")
            advanceUntilIdle()
            assertTrue(vm.state.value.missing)
        }

    @Test
    fun workspaceReportsAMissingSearchAsNull() =
        runTest(dispatcher) {
            val vm = SearchWorkspaceViewModel("gone", repository, FakeListingRepository())
            observe(vm.state)
            advanceUntilIdle()
            assertEquals(LoadState.Ready(null), vm.state.value)
        }

    @Test
    fun workspaceListsExactlyTheSearchListingsAndFollowsLiveChanges() =
        runTest(dispatcher) {
            val listings = FakeListingRepository()
            listings.seed(listing("a", searchId = "s1"), listing("other", searchId = "s2"))
            val vm = SearchWorkspaceViewModel("s1", repository, listings)
            observe(vm.listings)
            advanceUntilIdle()
            assertEquals(listOf("a"), ready(vm).listings.map { it.id })

            // Another member adds one and edits the first: no reopening needed.
            listings.seed(listing("b", searchId = "s1"))
            listings.update("a") { it.copy(facts = ListingFacts(title = "Apartamento com varanda")) }
            advanceUntilIdle()
            assertEquals(setOf("a", "b"), ready(vm).listings.map { it.id }.toSet())
            assertEquals(
                "Apartamento com varanda",
                ready(vm)
                    .listings
                    .first { it.id == "a" }
                    .facts.title,
            )
        }

    @Test
    fun workspaceReportsOfflineOnlyAfterAGracePeriod() =
        runTest(dispatcher) {
            val listings = FakeListingRepository()
            listings.seed(listing("a"))
            listings.fromCache.value = true
            val vm = SearchWorkspaceViewModel("s1", repository, listings)
            observe(vm.listings)
            runCurrent()
            // The cached list shows right away, without a banner yet.
            assertEquals(listOf("a"), ready(vm).listings.map { it.id })
            assertFalse(ready(vm).fromCache)

            advanceTimeBy(SearchWorkspaceViewModel.OFFLINE_GRACE + 1.milliseconds)
            assertTrue(ready(vm).fromCache)

            listings.fromCache.value = false
            runCurrent()
            assertFalse(ready(vm).fromCache)
        }

    @Test
    fun workspaceDoesNotFlashOfflineWhenTheServerAnswersQuickly() =
        runTest(dispatcher) {
            val listings = FakeListingRepository()
            listings.fromCache.value = true
            val vm = SearchWorkspaceViewModel("s1", repository, listings)
            observe(vm.listings)
            runCurrent()
            advanceTimeBy(500.milliseconds)
            listings.fromCache.value = false
            advanceUntilIdle()
            assertFalse(ready(vm).fromCache)
        }

    @Test
    fun workspaceKeepsTheChosenViewAndMarkerSelection() =
        runTest(dispatcher) {
            val vm = SearchWorkspaceViewModel("s1", repository, FakeListingRepository())
            assertEquals(WorkspaceViewState(), vm.view.value)
            vm.show(WorkspaceMode.Map)
            vm.selectPin("a")
            assertEquals(WorkspaceViewState(WorkspaceMode.Map, "a"), vm.view.value)
            vm.selectPin(null)
            vm.show(WorkspaceMode.List)
            assertEquals(WorkspaceViewState(WorkspaceMode.List, null), vm.view.value)
        }

    private fun ready(vm: SearchWorkspaceViewModel) = assertIs<LoadState.Ready<ListingFeed>>(vm.listings.value).value
}

private class RatingFake : EvaluationRepository {
    val values = MutableStateFlow<Map<String, List<Rating>>>(emptyMap())
    val subscriptions = mutableMapOf<String, Int>()
    val active = mutableSetOf<String>()

    override fun ratings(
        searchId: String,
        listingId: String,
    ) = values
        .map { it[listingId].orEmpty() }
        .onStart {
            subscriptions[listingId] = (subscriptions[listingId] ?: 0) + 1
            active += listingId
        }.onCompletion { active -= listingId }

    override fun comments(
        searchId: String,
        listingId: String,
    ) = flowOf(emptyList<Comment>())

    override suspend fun setStatus(
        listing: Listing,
        status: ListingStatus,
        uid: String,
    ): Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun rate(
        searchId: String,
        listingId: String,
        uid: String,
        stars: Int?,
    ): Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun addComment(
        searchId: String,
        listingId: String,
        authorId: String,
        text: String,
    ): Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun deleteComment(
        searchId: String,
        listingId: String,
        commentId: String,
    ): Outcome<Unit> = Outcome.Success(Unit)
}
