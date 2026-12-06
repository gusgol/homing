package com.gusgol.homing.core.domain.listing

import com.gusgol.homing.core.domain.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

/**
 * Where the household is with a listing. Shared by the whole Search and set only by people (AGENTS.md
 * §1, §2); the last change wins.
 */
enum class ListingStatus(
    /** As stored in Firestore; must match firebase/firestore.rules. */
    val key: String,
) {
    New("new"),
    Interested("interested"),
    WantToVisit("want_to_visit"),
    Visited("visited"),
    Rejected("rejected"),
    ;

    companion object {
        /** Missing or unknown values read as [New], so older listings and newer app versions still load. */
        fun fromKey(key: String?): ListingStatus = entries.firstOrNull { it.key == key } ?: New
    }
}

/** One member's own rating of a listing. Ratings are personal: never averaged or merged. */
data class Rating(
    val uid: String,
    val stars: Int,
    val updatedAt: Instant?,
) {
    companion object {
        const val MIN_STARS = 1
        const val MAX_STARS = 5

        fun isValid(stars: Int) = stars in MIN_STARS..MAX_STARS
    }
}

/** A shared comment. Its author is set by the backend rules to the caller; it can't be edited. */
data class Comment(
    val id: String,
    val authorId: String,
    val text: String,
    /** Null only while waiting for the server timestamp. */
    val createdAt: Instant?,
) {
    /** Authors delete their own comments; nobody edits them (ADR 0009). */
    fun canBeDeletedBy(uid: String) = authorId == uid
}

object CommentValidation {
    const val MAX_LENGTH = 2000

    /** The text to save, or null when it is blank or too long. */
    fun normalize(text: String): String? = text.trim().takeIf { it.isNotEmpty() && it.length <= MAX_LENGTH }
}

/**
 * Status, ratings and comments of a listing (ADR 0009). Reads fail with
 * [com.gusgol.homing.core.domain.DataException].
 */
interface EvaluationRepository {
    /** Sets the shared status, signed by [uid]. */
    suspend fun setStatus(
        listing: Listing,
        status: ListingStatus,
        uid: String,
    ): Outcome<Unit>

    /** Every member's rating of the listing, each kept apart. */
    fun ratings(
        searchId: String,
        listingId: String,
    ): Flow<List<Rating>>

    /** The caller's own rating of the listing, or null when unrated. */
    fun myRating(
        searchId: String,
        listingId: String,
        uid: String,
    ): Flow<Int?> = ratings(searchId, listingId).map { list -> list.firstOrNull { it.uid == uid }?.stars }

    /** Writes the caller's own rating; [stars] null removes it. */
    suspend fun rate(
        searchId: String,
        listingId: String,
        uid: String,
        stars: Int?,
    ): Outcome<Unit>

    /** Comments, oldest first. */
    fun comments(
        searchId: String,
        listingId: String,
    ): Flow<List<Comment>>

    suspend fun addComment(
        searchId: String,
        listingId: String,
        authorId: String,
        text: String,
    ): Outcome<Unit>

    suspend fun deleteComment(
        searchId: String,
        listingId: String,
        commentId: String,
    ): Outcome<Unit>
}
