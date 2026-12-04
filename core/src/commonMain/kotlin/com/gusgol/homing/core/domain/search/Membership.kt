package com.gusgol.homing.core.domain.search

import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** Roles are deliberately simple (issue #5): one owner, everyone else a member. */
enum class MemberRole { Owner, Member }

data class SearchMember(
    val uid: String,
    val displayName: String?,
    val role: MemberRole,
    val joinedAt: Instant?,
)

enum class InvitationStatus { Pending, Accepted, Revoked, Expired }

/**
 * An invitation to join one Search. Its id is the SHA-256 of a random token that only the link carries,
 * so the stored document never reveals the token (see [InviteToken]).
 */
data class Invitation(
    val id: String,
    val searchId: String,
    val searchName: String,
    /** Lowercased: only the account with this email can accept. */
    val email: String,
    val invitedBy: String,
    val invitedByName: String?,
    val createdAt: Instant?,
    val acceptedBy: String?,
    val acceptedAt: Instant?,
    val revokedAt: Instant?,
) {
    /** Null until the server timestamp is known. */
    val expiresAt: Instant? get() = createdAt?.plus(INVITATION_TTL)

    fun status(now: Instant): InvitationStatus =
        when {
            acceptedAt != null || acceptedBy != null -> InvitationStatus.Accepted
            revokedAt != null -> InvitationStatus.Revoked
            expiresAt?.let { now >= it } == true -> InvitationStatus.Expired
            else -> InvitationStatus.Pending
        }

    companion object {
        /** Must match the duration in firebase/firestore.rules. */
        val INVITATION_TTL = 7.days
    }
}

/** Members, invitations, and joining. Authorization is enforced by Security Rules, not the client. */
interface MembershipRepository {
    /** Everyone in the Search, readable by any member. */
    fun members(searchId: String): Flow<List<SearchMember>>

    /** Invitations of a Search; only its owner may read them. */
    fun invitations(searchId: String): Flow<List<Invitation>>

    /** Owner only. Waits for the server, since the link is useless until the invitation exists. */
    suspend fun invite(
        search: Search,
        inviter: AuthUser,
        email: String,
        token: InviteToken,
    ): Outcome<Unit>

    suspend fun revoke(
        searchId: String,
        invitationId: String,
    ): Outcome<Unit>

    /** Owner only; the owner can't be removed. */
    suspend fun removeMember(
        searchId: String,
        uid: String,
    ): Outcome<Unit>

    /** Any member except the owner. */
    suspend fun leave(
        searchId: String,
        uid: String,
    ): Outcome<Unit>

    /** The invitation a link points to, or null if it does not exist or is not addressed to the caller. */
    suspend fun invitation(link: InviteLink): Outcome<Invitation?>

    /** Joins the Search; the rules check the invitation is pending, unexpired, and for this account. */
    suspend fun accept(
        invitation: Invitation,
        user: AuthUser,
    ): Outcome<Unit>
}
