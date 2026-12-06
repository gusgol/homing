package com.gusgol.homing.data.firebase

import com.gusgol.homing.core.domain.DataException
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.listing.Comment
import com.gusgol.homing.core.domain.listing.EvaluationRepository
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.core.domain.listing.Rating
import dev.gitlive.firebase.firestore.BaseTimestamp
import dev.gitlive.firebase.firestore.Direction
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.ServerTimestampBehavior
import dev.gitlive.firebase.firestore.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

/**
 * Status on the listing document, `ratings/{uid}` and `comments/{commentId}` under it. Shape and rules:
 * ADR 0009 and firebase/firestore.rules.
 */
fun firestoreEvaluationRepository(): EvaluationRepository = FirestoreEvaluationRepository { FirebaseBackend.firestore }

internal class FirestoreEvaluationRepository(
    private val firestoreProvider: () -> FirebaseFirestore,
) : EvaluationRepository {
    private fun listing(
        searchId: String,
        listingId: String,
    ) = firestoreProvider()
        .collection("searches")
        .document(searchId)
        .collection(FirestoreListingRepository.LISTINGS)
        .document(listingId)

    // Optimistic: every member sees the change at once and it syncs when online.
    override suspend fun setStatus(
        listing: Listing,
        status: ListingStatus,
        uid: String,
    ): Outcome<Unit> =
        firestoreWrite({
            listing(listing.searchId, listing.id).update(StatusChange.serializer(), StatusChange(status.key, uid))
        }) {}

    override fun ratings(
        searchId: String,
        listingId: String,
    ): Flow<List<Rating>> =
        listing(searchId, listingId)
            .collection(RATINGS)
            .snapshots
            .map { snapshot ->
                snapshot.documents.map { document ->
                    val fields = document.data(RatingFields.serializer(), ServerTimestampBehavior.ESTIMATE)
                    Rating(uid = document.id, stars = fields.stars, updatedAt = fields.updatedAt?.toInstant())
                }
            }.catch { throw DataException(it.toDataError(), it) }

    override fun myRating(
        searchId: String,
        listingId: String,
        uid: String,
    ): Flow<Int?> =
        listing(searchId, listingId)
            .collection(RATINGS)
            .document(uid)
            .snapshots
            .map { snapshot ->
                if (!snapshot.exists) {
                    null
                } else {
                    snapshot
                        .data(RatingFields.serializer(), ServerTimestampBehavior.ESTIMATE)
                        .stars
                        .takeIf(Rating::isValid)
                }
            }.catch { throw DataException(it.toDataError(), it) }

    override suspend fun rate(
        searchId: String,
        listingId: String,
        uid: String,
        stars: Int?,
    ): Outcome<Unit> {
        val document = listing(searchId, listingId).collection(RATINGS).document(uid)
        return firestoreWrite({
            if (stars == null) {
                document.delete()
            } else {
                document.set(NewRating.serializer(), NewRating(uid = uid, stars = stars))
            }
        }) {}
    }

    override fun comments(
        searchId: String,
        listingId: String,
    ): Flow<List<Comment>> =
        listing(searchId, listingId)
            .collection(COMMENTS)
            .orderBy("createdAt", Direction.ASCENDING)
            .snapshots
            .map { snapshot ->
                snapshot.documents.map { document ->
                    val fields = document.data(CommentFields.serializer(), ServerTimestampBehavior.ESTIMATE)
                    Comment(document.id, fields.authorId, fields.text, fields.createdAt?.toInstant())
                }
            }.catch { throw DataException(it.toDataError(), it) }

    override suspend fun addComment(
        searchId: String,
        listingId: String,
        authorId: String,
        text: String,
    ): Outcome<Unit> {
        val id = newDocumentId()
        return firestoreWrite({
            listing(searchId, listingId)
                .collection(COMMENTS)
                .document(id)
                .set(NewComment.serializer(), NewComment(authorId = authorId, text = text))
        }) {}
    }

    override suspend fun deleteComment(
        searchId: String,
        listingId: String,
        commentId: String,
    ): Outcome<Unit> =
        firestoreWrite({ listing(searchId, listingId).collection(COMMENTS).document(commentId).delete() }) {}

    @Serializable
    internal data class StatusChange(
        val status: String,
        val statusUpdatedBy: String,
        val statusUpdatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class RatingFields(
        val uid: String = "",
        val stars: Int = 0,
        val updatedAt: Timestamp? = null,
    )

    @Serializable
    internal data class NewRating(
        val uid: String,
        val stars: Int,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class CommentFields(
        val authorId: String = "",
        val text: String = "",
        val createdAt: Timestamp? = null,
    )

    @Serializable
    internal data class NewComment(
        val authorId: String,
        val text: String,
        val createdAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    internal companion object {
        const val RATINGS = "ratings"
        const val COMMENTS = "comments"
    }
}
