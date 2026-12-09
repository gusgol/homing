package com.gusgol.homing.feature.listings

import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.listing.Comment
import com.gusgol.homing.core.domain.listing.EvaluationRepository
import com.gusgol.homing.core.domain.listing.FakeListingRepository
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.core.domain.listing.Rating
import com.gusgol.homing.core.domain.listing.listing
import com.gusgol.homing.core.domain.search.FakeMembershipRepository
import com.gusgol.homing.core.domain.search.FakeSearchRepository
import com.gusgol.homing.core.domain.search.MemberRole
import com.gusgol.homing.core.domain.search.MembershipRepository
import com.gusgol.homing.core.domain.search.SearchMember
import com.gusgol.homing.core.domain.search.search
import com.gusgol.homing.ui.LoadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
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
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ListingDetailViewModelTest {
    private lateinit var dispatcher: TestDispatcher
    private val searches = FakeSearchRepository()
    private val memberships = FakeMembershipRepository(searches)
    private val listings = FakeListingRepository()

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        // alice owns s1; bob and carol are members.
        searches.seed(search("s1", "alice", "bob", "carol"))
        memberships.seedMembers(
            "s1",
            SearchMember("alice", "Alice", MemberRole.Owner, null),
            SearchMember("bob", "Bob", MemberRole.Member, null),
            SearchMember("carol", "Carol", MemberRole.Member, null),
        )
        listings.seed(listing("l1", capturedBy = "bob"))
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.open(
        user: String,
        id: String = "l1",
    ): ListingDetailViewModel {
        val vm = ListingDetailViewModel("s1", id, user, listings, FakeEvaluations, searches, memberships)
        vm.detail.launchIn(backgroundScope)
        advanceUntilIdle()
        return vm
    }

    private fun ListingDetailViewModel.ready() = (detail.value as LoadState.Ready).value

    @Test
    fun headerFollowsTheSearchName() =
        runTest(dispatcher) {
            val vm = open("alice")
            assertEquals("Search s1", vm.ready()?.searchName)

            searches.seed(search("s1", "alice", "bob", "carol", name = "Next apartment"))
            advanceUntilIdle()
            assertEquals("Next apartment", vm.ready()?.searchName)
        }

    @Test
    fun namesWhoAddedAndWhoLastEdited() =
        runTest(dispatcher) {
            val vm = open("alice")
            assertEquals(Person.Member("Bob"), vm.ready()?.addedBy)
            assertNull(vm.ready()?.editedBy)

            listings.update("l1") { it.copy(updatedBy = "alice") }
            advanceUntilIdle()
            assertEquals(Person.You, vm.ready()?.editedBy)
        }

    @Test
    fun aFormerMemberIsNamedNeutrally() =
        runTest(dispatcher) {
            listings.seed(listing("l2", capturedBy = "dave"))
            assertEquals(Person.Someone, open("bob", "l2").ready()?.addedBy)
        }

    @Test
    fun whoAddedItAndTheOwnerCanDeleteOtherMembersCannot() =
        runTest(dispatcher) {
            assertTrue(open("bob").ready()!!.canDelete)
            assertTrue(open("alice").ready()!!.canDelete)

            val carol = open("carol")
            assertFalse(carol.ready()!!.canDelete)
            carol.askToDelete()
            carol.delete()
            advanceUntilIdle()
            assertFalse(carol.state.value.confirmingDelete)
            assertTrue(listings.deleted.isEmpty())
        }

    @Test
    fun deletingAsksFirstThenRemovesTheListing() =
        runTest(dispatcher) {
            val vm = open("bob")
            vm.askToDelete()
            assertTrue(vm.state.value.confirmingDelete)
            vm.cancelDelete()
            assertFalse(vm.state.value.confirmingDelete)
            assertTrue(listings.deleted.isEmpty())

            vm.askToDelete()
            vm.delete()
            advanceUntilIdle()
            assertEquals(listOf("l1"), listings.deleted)
            assertTrue(vm.state.value.deleted)
        }

    @Test
    fun aFailedDeleteKeepsTheListingAndSaysSo() =
        runTest(dispatcher) {
            listings.writeError = DataError.PermissionDenied
            val vm = open("bob")
            vm.askToDelete()
            vm.delete()
            advanceUntilIdle()
            assertTrue(vm.state.value.deleteFailed)
            assertEquals(DataError.PermissionDenied, vm.state.value.error)
            assertFalse(vm.state.value.deleted)
            assertEquals("l1", vm.ready()?.listing?.id)
        }

    @Test
    fun aListingRemovedElsewhereShowsAsMissing() =
        runTest(dispatcher) {
            val vm = open("alice")
            listings.delete(vm.ready()!!.listing)
            advanceUntilIdle()
            assertNull(vm.ready())
        }

    @Test
    fun detailAndEvaluationShareOneMembersListenerAndStopWhenIdle() =
        runTest(dispatcher) {
            val countingMemberships = CountingMembershipRepository(memberships)
            val detailVm =
                ListingDetailViewModel("s1", "l1", "alice", listings, FakeEvaluations, searches, countingMemberships)
            val evaluationVm =
                ListingEvaluationViewModel(
                    "s1",
                    "l1",
                    "alice",
                    FakeEvaluations,
                    countingMemberships,
                    sharedMembers = detailVm.members,
                )
            runCurrent()
            // Neither ViewModel subscribes before UI collects (WhileSubscribed is not defeated by init).
            assertEquals(0, countingMemberships.subscriptions)
            assertEquals(0, countingMemberships.active)

            val detailJob = detailVm.detail.launchIn(backgroundScope)
            val evaluationJob = evaluationVm.evaluation.launchIn(backgroundScope)
            runCurrent()
            assertEquals(1, countingMemberships.subscriptions)
            assertEquals(1, countingMemberships.active)
            assertEquals(Person.Member("Bob"), detailVm.ready()?.addedBy)

            // Cancelling UI collection stops the shared members listener after the stop timeout.
            detailJob.cancel()
            evaluationJob.cancel()
            advanceTimeBy(6.seconds)
            runCurrent()
            assertEquals(0, countingMemberships.active)
        }
}

private class CountingMembershipRepository(
    private val delegate: MembershipRepository,
) : MembershipRepository by delegate {
    var subscriptions = 0
    var active = 0

    override fun members(searchId: String): Flow<List<SearchMember>> =
        delegate
            .members(searchId)
            .onStart {
                subscriptions++
                active++
            }.onCompletion { active-- }
}

private object FakeEvaluations : EvaluationRepository {
    override suspend fun setStatus(
        listing: Listing,
        status: ListingStatus,
        uid: String,
    ): Outcome<Unit> = Outcome.Success(Unit)

    override fun ratings(
        searchId: String,
        listingId: String,
    ) = flowOf(emptyList<Rating>())

    override suspend fun rate(
        searchId: String,
        listingId: String,
        uid: String,
        stars: Int?,
    ): Outcome<Unit> = Outcome.Success(Unit)

    override fun comments(
        searchId: String,
        listingId: String,
    ) = flowOf(emptyList<Comment>())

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
