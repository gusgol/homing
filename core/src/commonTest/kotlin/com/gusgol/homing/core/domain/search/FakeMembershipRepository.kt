package com.gusgol.homing.core.domain.search

import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory membership over a [FakeSearchRepository], mirroring the Security Rules' outcomes. */
class FakeMembershipRepository(
    private val searches: FakeSearchRepository,
) : MembershipRepository {
    private val members = MutableStateFlow<Map<String, List<SearchMember>>>(emptyMap())
    private val invitations = MutableStateFlow<Map<String, List<Invitation>>>(emptyMap())

    /** The caller, for the rules that depend on who is asking. */
    var caller: AuthUser? = null
    var writeError: DataError? = null
    val writes = mutableListOf<String>()

    fun seedMembers(
        searchId: String,
        vararg list: SearchMember,
    ) {
        members.value = members.value + (searchId to list.toList())
    }

    fun seedInvitation(invitation: Invitation) {
        invitations.value =
            invitations.value + (invitation.searchId to (invitations.value[invitation.searchId].orEmpty() + invitation))
    }

    fun invitationsOf(searchId: String) = invitations.value[searchId].orEmpty()

    override fun members(searchId: String): Flow<List<SearchMember>> = members.map { it[searchId].orEmpty() }

    override fun invitations(searchId: String): Flow<List<Invitation>> = invitations.map { it[searchId].orEmpty() }

    override suspend fun invite(
        search: Search,
        inviter: AuthUser,
        email: String,
        token: InviteToken,
    ): Outcome<Unit> {
        writes += "invite:${search.id}:$email"
        writeError?.let { return Outcome.Failure(it) }
        seedInvitation(
            Invitation(
                id = token.hash,
                searchId = search.id,
                searchName = search.name,
                email = email,
                invitedBy = inviter.uid,
                invitedByName = inviter.displayName,
                createdAt = FakeSearchRepository.NOW,
                acceptedBy = null,
                acceptedAt = null,
                revokedAt = null,
            ),
        )
        return Outcome.Success(Unit)
    }

    override suspend fun revoke(
        searchId: String,
        invitationId: String,
    ): Outcome<Unit> {
        writes += "revoke:$searchId:$invitationId"
        writeError?.let { return Outcome.Failure(it) }
        updateInvitation(searchId, invitationId) { it.copy(revokedAt = FakeSearchRepository.NOW) }
        return Outcome.Success(Unit)
    }

    override suspend fun removeMember(
        searchId: String,
        uid: String,
    ): Outcome<Unit> {
        writes += "remove:$searchId:$uid"
        writeError?.let { return Outcome.Failure(it) }
        members.value = members.value + (searchId to members.value[searchId].orEmpty().filterNot { it.uid == uid })
        return Outcome.Success(Unit)
    }

    override suspend fun leave(
        searchId: String,
        uid: String,
    ): Outcome<Unit> {
        writes += "leave:$searchId:$uid"
        return removeMember(searchId, uid).also { writes.removeAt(writes.lastIndex) }
    }

    override suspend fun invitation(link: InviteLink): Outcome<Invitation?> {
        val found = invitationsOf(link.searchId).firstOrNull { it.id == link.invitationId }
        val email = caller?.email?.lowercase()
        // The rules let only the owner or the invited account read an invitation.
        val visible = found?.takeIf { it.email == email || it.invitedBy == caller?.uid }
        return Outcome.Success(visible)
    }

    override suspend fun accept(
        invitation: Invitation,
        user: AuthUser,
    ): Outcome<Unit> {
        writes += "accept:${invitation.searchId}:${user.uid}"
        writeError?.let { return Outcome.Failure(it) }
        updateInvitation(invitation.searchId, invitation.id) {
            it.copy(acceptedBy = user.uid, acceptedAt = FakeSearchRepository.NOW)
        }
        seedMembers(
            invitation.searchId,
            *(
                members.value[invitation.searchId].orEmpty() +
                    SearchMember(user.uid, user.displayName, MemberRole.Member, FakeSearchRepository.NOW)
            ).toTypedArray(),
        )
        return Outcome.Success(Unit)
    }

    private fun updateInvitation(
        searchId: String,
        id: String,
        change: (Invitation) -> Invitation,
    ) {
        invitations.value =
            invitations.value +
            (searchId to invitations.value[searchId].orEmpty().map { if (it.id == id) change(it) else it })
    }
}

fun invitation(
    searchId: String = "s1",
    email: String = "bob@example.test",
    token: InviteToken = InviteToken("a".repeat(64)),
    createdAt: kotlin.time.Instant? = FakeSearchRepository.NOW,
) = Invitation(token.hash, searchId, "Search $searchId", email, "alice", "Alice", createdAt, null, null, null)
