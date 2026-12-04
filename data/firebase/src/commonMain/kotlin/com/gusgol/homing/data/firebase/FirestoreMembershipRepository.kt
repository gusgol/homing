package com.gusgol.homing.data.firebase

import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.DataException
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.search.Invitation
import com.gusgol.homing.core.domain.search.InviteLink
import com.gusgol.homing.core.domain.search.InviteToken
import com.gusgol.homing.core.domain.search.MemberRole
import com.gusgol.homing.core.domain.search.MembershipRepository
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.core.domain.search.SearchMember
import dev.gitlive.firebase.firestore.BaseTimestamp
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.FieldValue
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.ServerTimestampBehavior
import dev.gitlive.firebase.firestore.Source
import dev.gitlive.firebase.firestore.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

/**
 * `searches/{id}/members/{uid}` and `searches/{id}/invitations/{sha256(token)}`. Every rule that makes
 * this safe lives in firebase/firestore.rules (ADR 0004); the client only shapes the writes.
 */
fun firestoreMembershipRepository(): MembershipRepository = FirestoreMembershipRepository { FirebaseBackend.firestore }

internal class FirestoreMembershipRepository(
    private val firestoreProvider: () -> FirebaseFirestore,
) : MembershipRepository {
    private val firestore get() = firestoreProvider()

    private fun search(searchId: String) = firestore.collection(SEARCHES).document(searchId)

    override fun members(searchId: String): Flow<List<SearchMember>> =
        search(searchId)
            .collection(MEMBERS)
            .snapshots
            .map { snapshot ->
                snapshot.documents
                    .map { it.toMember() }
                    .sortedWith(compareBy<SearchMember> { it.role != MemberRole.Owner }.thenBy { it.joinedAt })
            }.catch { throw DataException(it.toDataError(), it) }

    override fun invitations(searchId: String): Flow<List<Invitation>> =
        search(searchId)
            .collection(INVITATIONS)
            .snapshots
            .map { snapshot ->
                snapshot.documents.map { it.toInvitation(searchId) }.sortedByDescending { it.createdAt }
            }.catch { throw DataException(it.toDataError(), it) }

    override suspend fun invite(
        search: Search,
        inviter: AuthUser,
        email: String,
        token: InviteToken,
    ): Outcome<Unit> =
        firestoreWrite(
            {
                search(search.id).collection(INVITATIONS).document(token.hash).set(
                    NewInvitation.serializer(),
                    NewInvitation(
                        email = email.trim().lowercase(),
                        searchName = search.name,
                        invitedBy = inviter.uid,
                        invitedByName = inviter.displayName,
                    ),
                )
            },
            requireAck = true,
        ) {}

    override suspend fun revoke(
        searchId: String,
        invitationId: String,
    ): Outcome<Unit> =
        firestoreWrite({
            search(searchId).collection(INVITATIONS).document(invitationId).update(
                "revokedAt" to FieldValue.serverTimestamp,
            )
        }) {}

    override suspend fun removeMember(
        searchId: String,
        uid: String,
    ): Outcome<Unit> =
        firestoreWrite({
            firestore
                .batch()
                .update(search(searchId), "memberIds" to FieldValue.arrayRemove(uid))
                .delete(search(searchId).collection(MEMBERS).document(uid))
                .commit()
        }) {}

    override suspend fun leave(
        searchId: String,
        uid: String,
    ): Outcome<Unit> = removeMember(searchId, uid)

    override suspend fun invitation(link: InviteLink): Outcome<Invitation?> =
        try {
            val snapshot =
                search(link.searchId).collection(INVITATIONS).document(link.invitationId).get(Source.SERVER)
            Outcome.Success(if (snapshot.exists) snapshot.toInvitation(link.searchId) else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Rules hide invitations addressed to another account; to the caller that is "no invitation".
            when (val error = e.toDataError()) {
                DataError.PermissionDenied -> Outcome.Success(null)
                else -> Outcome.Failure(error)
            }
        }

    override suspend fun accept(
        invitation: Invitation,
        user: AuthUser,
    ): Outcome<Unit> {
        val searchRef = search(invitation.searchId)
        return firestoreWrite(
            {
                firestore
                    .batch()
                    .update(
                        searchRef.collection(INVITATIONS).document(invitation.id),
                        "acceptedBy" to user.uid,
                        "acceptedAt" to FieldValue.serverTimestamp,
                    ).update(searchRef, "memberIds" to FieldValue.arrayUnion(user.uid))
                    .set(
                        searchRef.collection(MEMBERS).document(user.uid),
                        JoinedMember.serializer(),
                        JoinedMember(uid = user.uid, displayName = user.displayName, invitationId = invitation.id),
                    ).commit()
            },
            requireAck = true,
        ) {}
    }

    @Serializable
    internal data class MemberFields(
        val uid: String = "",
        val role: String = "",
        val displayName: String? = null,
        val joinedAt: Timestamp? = null,
    )

    @Serializable
    internal data class InvitationFields(
        val email: String = "",
        val searchName: String = "",
        val invitedBy: String = "",
        val invitedByName: String? = null,
        val createdAt: Timestamp? = null,
        val acceptedBy: String? = null,
        val acceptedAt: Timestamp? = null,
        val revokedAt: Timestamp? = null,
    )

    @Serializable
    internal data class NewInvitation(
        val email: String,
        val role: String = ROLE_MEMBER,
        val searchName: String,
        val invitedBy: String,
        val invitedByName: String?,
        val createdAt: BaseTimestamp = Timestamp.ServerTimestamp,
        val acceptedBy: String? = null,
        val acceptedAt: Timestamp? = null,
        val revokedAt: Timestamp? = null,
    )

    @Serializable
    internal data class JoinedMember(
        val uid: String,
        val role: String = ROLE_MEMBER,
        val displayName: String?,
        val joinedAt: BaseTimestamp = Timestamp.ServerTimestamp,
        val invitationId: String,
    )

    internal companion object {
        const val SEARCHES = "searches"
        const val MEMBERS = "members"
        const val INVITATIONS = "invitations"
        const val ROLE_OWNER = "owner"
        const val ROLE_MEMBER = "member"
    }
}

internal fun DocumentSnapshot.toMember(): SearchMember {
    val fields = data(FirestoreMembershipRepository.MemberFields.serializer(), ServerTimestampBehavior.ESTIMATE)
    return SearchMember(
        uid = fields.uid.ifEmpty { id },
        displayName = fields.displayName,
        role = if (fields.role == FirestoreMembershipRepository.ROLE_OWNER) MemberRole.Owner else MemberRole.Member,
        joinedAt = fields.joinedAt?.toInstant(),
    )
}

internal fun DocumentSnapshot.toInvitation(searchId: String): Invitation {
    val fields = data(FirestoreMembershipRepository.InvitationFields.serializer(), ServerTimestampBehavior.ESTIMATE)
    return Invitation(
        id = id,
        searchId = searchId,
        searchName = fields.searchName,
        email = fields.email,
        invitedBy = fields.invitedBy,
        invitedByName = fields.invitedByName,
        createdAt = fields.createdAt?.toInstant(),
        acceptedBy = fields.acceptedBy,
        acceptedAt = fields.acceptedAt?.toInstant(),
        revokedAt = fields.revokedAt?.toInstant(),
    )
}
