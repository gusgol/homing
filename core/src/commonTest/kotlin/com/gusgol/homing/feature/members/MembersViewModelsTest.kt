package com.gusgol.homing.feature.members

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.auth.alice
import com.gusgol.homing.core.domain.search.FakeMembershipRepository
import com.gusgol.homing.core.domain.search.FakeSearchRepository
import com.gusgol.homing.core.domain.search.InviteLink
import com.gusgol.homing.core.domain.search.InviteToken
import com.gusgol.homing.core.domain.search.MemberRole
import com.gusgol.homing.core.domain.search.SearchMember
import com.gusgol.homing.core.domain.search.invitation
import com.gusgol.homing.core.domain.search.search
import com.gusgol.homing.ui.LoadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

private val bob = AuthUser(uid = "bob", email = "bob@example.test", displayName = "Bob", avatarUrl = null)

private class FixedClock(
    var instant: Instant = FakeSearchRepository.NOW,
) : Clock {
    override fun now() = instant
}

@OptIn(ExperimentalCoroutinesApi::class)
class MembersViewModelsTest {
    private lateinit var dispatcher: TestDispatcher
    private val searches = FakeSearchRepository()
    private val memberships = FakeMembershipRepository(searches)
    private val clock = FixedClock()
    private val token = InviteToken("b".repeat(64))

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        searches.seed(search("s1", "alice", "bob"))
        memberships.seedMembers(
            "s1",
            SearchMember("alice", "Alice", MemberRole.Owner, FakeSearchRepository.NOW),
            SearchMember("bob", "Bob", MemberRole.Member, FakeSearchRepository.NOW),
        )
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theOwnerSeesMembersAndOnlyPendingInvitations() =
        runTest(dispatcher) {
            memberships.seedInvitation(invitation(email = "carol@example.test", token = InviteToken("1".repeat(64))))
            memberships.seedInvitation(
                invitation(email = "dan@example.test", token = InviteToken("2".repeat(64)))
                    .copy(revokedAt = FakeSearchRepository.NOW),
            )
            memberships.seedInvitation(
                invitation(
                    email = "erin@example.test",
                    token = InviteToken("3".repeat(64)),
                    createdAt = FakeSearchRepository.NOW - 8.days,
                ),
            )
            val vm = MembersViewModel(alice, "s1", searches, memberships, clock)
            vm.state.launchIn(backgroundScope)
            advanceUntilIdle()

            val content = assertNotNull(assertIs<LoadState.Ready<MembersContent?>>(vm.state.value).value)
            assertTrue(content.isOwner)
            assertEquals(listOf("alice", "bob"), content.members.map { it.uid })
            assertEquals(listOf("carol@example.test"), content.pendingInvitations.map { it.email })
        }

    @Test
    fun aMemberDoesNotLoadInvitations() =
        runTest(dispatcher) {
            memberships.seedInvitation(invitation(email = "carol@example.test"))
            val vm = MembersViewModel(bob, "s1", searches, memberships, clock)
            vm.state.launchIn(backgroundScope)
            advanceUntilIdle()

            val content = assertNotNull(assertIs<LoadState.Ready<MembersContent?>>(vm.state.value).value)
            assertEquals(false, content.isOwner)
            assertTrue(content.pendingInvitations.isEmpty())
        }

    @Test
    fun removeRevokeAndLeaveCallTheRepository() =
        runTest(dispatcher) {
            val owner = MembersViewModel(alice, "s1", searches, memberships, clock)
            owner.remove("bob")
            advanceUntilIdle()
            owner.revoke("inv")
            advanceUntilIdle()
            val member = MembersViewModel(bob, "s1", searches, memberships, clock)
            member.leave()
            advanceUntilIdle()

            assertEquals(listOf("remove:s1:bob", "revoke:s1:inv", "leave:s1:bob"), memberships.writes)
            assertTrue(member.actions.value.left)
        }

    @Test
    fun aFailedActionKeepsTheScreenAndShowsTheError() =
        runTest(dispatcher) {
            memberships.writeError = DataError.PermissionDenied
            val vm = MembersViewModel(alice, "s1", searches, memberships, clock)
            vm.remove("bob")
            advanceUntilIdle()

            assertEquals(DataError.PermissionDenied, vm.actions.value.error)
            assertEquals(false, vm.actions.value.busy)
            vm.dismissError()
            assertNull(vm.actions.value.error)
        }

    @Test
    fun inviteValidatesTheEmailAndRefusesTheOwnersOwn() =
        runTest(dispatcher) {
            val vm = InviteMemberViewModel(alice, "s1", searches, memberships) { ByteArray(it) }
            vm.submit()
            assertEquals(FieldError.Required, vm.state.value.emailError)

            vm.email.setTextAndPlaceCursorAtEnd(" Alice@Example.test ")
            vm.submit()
            assertEquals(FieldError.OwnEmail, vm.state.value.emailError)
            assertTrue(memberships.writes.isEmpty())
        }

    @Test
    fun inviteStoresOnlyTheTokenHashAndReturnsTheLink() =
        runTest(dispatcher) {
            val vm = InviteMemberViewModel(alice, "s1", searches, memberships) { ByteArray(it) { 7 } }
            vm.email.setTextAndPlaceCursorAtEnd("Carol@Example.test")
            vm.submit()
            advanceUntilIdle()

            val created = assertNotNull(vm.state.value.created)
            assertEquals("carol@example.test", created.email)
            val link = assertNotNull(InviteLink.parse(created.link))
            val stored = memberships.invitationsOf("s1").single()
            assertEquals(link.invitationId, stored.id)
            assertTrue(link.token.value !in stored.toString())
        }

    @Test
    fun theInvitedAccountCanJoin() =
        runTest(dispatcher) {
            memberships.seedInvitation(invitation(email = "carol@example.test", token = token))
            val carol = AuthUser("carol", "Carol@example.test", "Carol", null)
            memberships.caller = carol
            val vm = JoinSearchViewModel(carol, InviteLink("s1", token), memberships, clock)
            advanceUntilIdle()
            assertIs<JoinState.Ready>(vm.state.value)

            vm.accept()
            advanceUntilIdle()

            assertEquals(JoinState.Joined("s1"), vm.state.value)
            assertEquals(listOf("accept:s1:carol"), memberships.writes)
        }

    @Test
    fun joinExplainsWhyALinkCannotBeUsed() =
        runTest(dispatcher) {
            memberships.seedInvitation(invitation(email = "carol@example.test", token = token))
            val link = InviteLink("s1", token)

            // Another account: the rules hide the invitation.
            memberships.caller = bob
            assertEquals(JoinState.Invalid, join(bob, link))

            // The owner can read it but not accept it.
            memberships.caller = alice
            assertEquals(JoinState.WrongAccount("carol@example.test"), join(alice, link))

            val carol = AuthUser("carol", "carol@example.test", null, null)
            memberships.caller = carol
            clock.instant = FakeSearchRepository.NOW + 7.days
            assertEquals(JoinState.Expired, join(carol, link))

            clock.instant = FakeSearchRepository.NOW
            memberships.revoke("s1", token.hash)
            assertEquals(JoinState.Revoked, join(carol, link))
        }

    @Test
    fun anAlreadyUsedInvitationOpensTheSearchForItsAcceptor() =
        runTest(dispatcher) {
            val carol = AuthUser("carol", "carol@example.test", null, null)
            memberships.seedInvitation(
                invitation(email = "carol@example.test", token = token)
                    .copy(acceptedBy = "carol", acceptedAt = FakeSearchRepository.NOW),
            )
            memberships.caller = carol
            assertEquals(JoinState.Joined("s1"), join(carol, InviteLink("s1", token)))
            memberships.caller = alice
            assertEquals(JoinState.Used, join(alice, InviteLink("s1", token)))
        }

    @Test
    fun openInviteFindsTheLinkInPastedText() {
        val vm = OpenInviteViewModel()
        vm.submit()
        assertEquals(FieldError.Required, vm.state.value.error)

        vm.text.setTextAndPlaceCursorAtEnd("not a link")
        vm.submit()
        assertEquals(FieldError.InvalidInviteLink, vm.state.value.error)

        vm.text.setTextAndPlaceCursorAtEnd("Oi! ${InviteLink("s1", token).format()}")
        vm.submit()
        assertEquals(
            "s1",
            vm.state.value.link
                ?.searchId,
        )
        vm.consumed()
        assertNull(vm.state.value.link)
    }

    private fun kotlinx.coroutines.test.TestScope.join(
        user: AuthUser,
        link: InviteLink,
    ): JoinState {
        val vm = JoinSearchViewModel(user, link, memberships, clock)
        advanceUntilIdle()
        return vm.state.value
    }
}
