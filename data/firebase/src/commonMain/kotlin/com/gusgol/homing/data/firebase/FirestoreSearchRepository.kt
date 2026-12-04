package com.gusgol.homing.data.firebase

import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.DataException
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.core.domain.search.SearchDraft
import com.gusgol.homing.core.domain.search.SearchRepository
import dev.gitlive.firebase.firestore.BaseTimestamp
import dev.gitlive.firebase.firestore.Direction
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.FirebaseFirestoreException
import dev.gitlive.firebase.firestore.FirestoreExceptionCode
import dev.gitlive.firebase.firestore.ServerTimestampBehavior
import dev.gitlive.firebase.firestore.Timestamp
import dev.gitlive.firebase.firestore.code
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** `searches/{searchId}` and `searches/{searchId}/members/{uid}`. Shape and rules: firebase/firestore.rules. */
fun firestoreSearchRepository(): SearchRepository = FirestoreSearchRepository { FirebaseBackend.firestore }

internal class FirestoreSearchRepository(
    private val firestoreProvider: () -> FirebaseFirestore,
) : SearchRepository {
    private val firestore get() = firestoreProvider()

    private val searches get() = firestore.collection(SEARCHES)

    override fun searchesFor(uid: String): Flow<List<Search>> =
        searches
            .where { "memberIds" contains uid }
            .orderBy("updatedAt", Direction.DESCENDING)
            .snapshots
            .map { snapshot -> snapshot.documents.map { it.toSearch() } }
            .catch { throw DataException(it.toDataError(), it) }

    override fun search(searchId: String): Flow<Search?> =
        searches
            .document(searchId)
            .snapshots
            .map { if (it.exists) it.toSearch() else null }
            .catch { error ->
                // Rules deny reads of Searches the caller is not a member of; treat as absent.
                if (error.toDataError() ==
                    DataError.PermissionDenied
                ) {
                    emit(null)
                } else {
                    throw DataException(error.toDataError(), error)
                }
            }

    override suspend fun create(
        owner: AuthUser,
        draft: SearchDraft,
    ): Outcome<String> {
        val id = newDocumentId()
        val search = searches.document(id)
        val batch =
            firestore
                .batch()
                .set(
                    search,
                    NewSearch.serializer(),
                    NewSearch(draft.name, draft.description, owner.uid, listOf(owner.uid)),
                ).set(
                    search.collection(MEMBERS).document(owner.uid),
                    NewMember.serializer(),
                    NewMember(uid = owner.uid, role = ROLE_OWNER, displayName = owner.displayName),
                )
        return write(batch::commit) { id }
    }

    override suspend fun update(
        searchId: String,
        draft: SearchDraft,
    ): Outcome<Unit> =
        write(
            { searches.document(searchId).update(SearchEdit.serializer(), SearchEdit(draft.name, draft.description)) },
        ) {}

    /**
     * Firestore applies writes to the local cache at once and the listeners update immediately, but
     * the call only returns once the server acknowledges. Offline that never happens, so after a short
     * wait the write is reported as done and syncs later (the UI already shows it).
     */
    private suspend fun <T> write(
        block: suspend () -> Unit,
        result: () -> T,
    ): Outcome<T> =
        try {
            withTimeout(WRITE_ACK_TIMEOUT) { block() }
            Outcome.Success(result())
        } catch (e: TimeoutCancellationException) {
            Outcome.Success(result())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Outcome.Failure(e.toDataError())
        }

    @Serializable
    internal data class SearchFields(
        val name: String = "",
        val description: String? = null,
        val ownerId: String = "",
        val memberIds: List<String> = emptyList(),
        val createdAt: Timestamp? = null,
        val updatedAt: Timestamp? = null,
    )

    @Serializable
    internal data class NewSearch(
        val name: String,
        val description: String?,
        val ownerId: String,
        val memberIds: List<String>,
        val createdAt: BaseTimestamp = Timestamp.ServerTimestamp,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class SearchEdit(
        val name: String,
        val description: String?,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class NewMember(
        val uid: String,
        val role: String,
        val displayName: String?,
        val joinedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    private companion object {
        const val SEARCHES = "searches"
        const val MEMBERS = "members"
        const val ROLE_OWNER = "owner"
        val WRITE_ACK_TIMEOUT = 8.seconds
    }
}

private fun DocumentSnapshot.toSearch(): Search {
    // ESTIMATE: a local write shows its own time until the server timestamp arrives.
    val fields = data(FirestoreSearchRepository.SearchFields.serializer(), ServerTimestampBehavior.ESTIMATE)
    return Search(
        id = id,
        name = fields.name,
        description = fields.description,
        ownerId = fields.ownerId,
        memberIds = fields.memberIds,
        createdAt = fields.createdAt?.toInstant(),
        updatedAt = fields.updatedAt?.toInstant(),
    )
}

internal fun Timestamp.toInstant(): Instant = Instant.fromEpochSeconds(seconds, nanoseconds)

private const val ID_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"

/** Same shape as Firestore auto ids (20 chars), generated here so a batch can reference the new id. */
internal fun newDocumentId(): String =
    CharArray(20) {
        ID_ALPHABET[Random.nextInt(ID_ALPHABET.length)]
    }.concatToString()

internal fun Throwable.toDataError(): DataError =
    when ((this as? FirebaseFirestoreException)?.code) {
        FirestoreExceptionCode.UNAVAILABLE, FirestoreExceptionCode.DEADLINE_EXCEEDED -> DataError.Offline
        FirestoreExceptionCode.PERMISSION_DENIED, FirestoreExceptionCode.UNAUTHENTICATED -> DataError.PermissionDenied
        FirestoreExceptionCode.NOT_FOUND -> DataError.NotFound
        else -> DataError.Unknown
    }
