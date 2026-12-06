package com.gusgol.homing.feature.listings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.listing.Comment
import com.gusgol.homing.core.domain.listing.CommentValidation
import com.gusgol.homing.core.domain.listing.EvaluationRepository
import com.gusgol.homing.core.domain.listing.Rating
import com.gusgol.homing.core.domain.search.MembershipRepository
import com.gusgol.homing.core.domain.search.SearchMember
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.retryableState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

/** Another member's rating, shown apart from the user's own; never averaged (AGENTS.md §2). */
data class MemberRating(
    val person: Person,
    val stars: Int,
)

data class CommentItem(
    val comment: Comment,
    val author: Person,
    val canDelete: Boolean,
)

data class ListingEvaluation(
    /** The user's own rating, or null when they haven't rated. */
    val myStars: Int?,
    val others: List<MemberRating>,
    val comments: List<CommentItem>,
)

data class ListingEvaluationUiState(
    val sending: Boolean = false,
    /** The comment is blank or longer than [CommentValidation.MAX_LENGTH]. */
    val invalidComment: Boolean = false,
    val error: DataError? = null,
)

/** The user's rating, everyone else's ratings, and the shared comment thread of one listing. */
class ListingEvaluationViewModel(
    private val searchId: String,
    private val listingId: String,
    private val userId: String,
    private val evaluations: EvaluationRepository,
    memberships: MembershipRepository,
    private val clock: Clock = Clock.System,
    sharedMembers: Flow<List<SearchMember>>? = null,
) : ViewModel() {
    private val retries = MutableStateFlow(0)

    val evaluation: StateFlow<LoadState<ListingEvaluation>> =
        retryableState(retries) {
            // Names only decorate; ratings and comments load without them.
            val members =
                sharedMembers
                    ?: memberships.members(searchId).catch { emit(emptyList()) }.onStart { emit(emptyList()) }
            combine(evaluations.ratings(searchId, listingId), evaluations.comments(searchId, listingId), members) {
                ratings,
                comments,
                people,
                ->
                ListingEvaluation(
                    myStars = ratings.firstOrNull { it.uid == userId }?.stars,
                    others =
                        ratings
                            .filter { it.uid != userId && Rating.isValid(it.stars) }
                            .map { MemberRating(person(it.uid, userId, people), it.stars) },
                    comments =
                        comments.map {
                            CommentItem(
                                it,
                                person(it.authorId, userId, people),
                                it.canBeDeletedBy(userId),
                            )
                        },
                )
            }
        }

    val draft = TextFieldState()
    private val mutableState = MutableStateFlow(ListingEvaluationUiState())
    val state: StateFlow<ListingEvaluationUiState> = mutableState.asStateFlow()

    fun now(): Instant = clock.now()

    fun retry() = retries.update { it + 1 }

    /** Sets the user's own rating; choosing the current value again removes it. */
    fun rate(stars: Int) {
        if (!Rating.isValid(stars)) return
        val current = (evaluation.value as? LoadState.Ready)?.value?.myStars
        val next = if (current == stars) null else stars
        viewModelScope.launch {
            val result = evaluations.rate(searchId, listingId, userId, next)
            mutableState.update { it.copy(error = (result as? Outcome.Failure)?.error) }
        }
    }

    fun onDraftEdited() = mutableState.update { it.copy(invalidComment = false, error = null) }

    fun sendComment() {
        if (mutableState.value.sending) return
        val text = CommentValidation.normalize(draft.text.toString())
        if (text == null) {
            mutableState.update { it.copy(invalidComment = draft.text.isNotBlank()) }
            return
        }
        mutableState.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            when (val result = evaluations.addComment(searchId, listingId, userId, text)) {
                is Outcome.Success -> {
                    draft.clearText()
                    mutableState.update { it.copy(sending = false) }
                }

                is Outcome.Failure -> {
                    // The draft stays so nothing typed is lost.
                    mutableState.update { it.copy(sending = false, error = result.error) }
                }
            }
        }
    }

    fun deleteComment(item: CommentItem) {
        if (!item.canDelete) return
        viewModelScope.launch {
            val result = evaluations.deleteComment(searchId, listingId, item.comment.id)
            mutableState.update { it.copy(error = (result as? Outcome.Failure)?.error) }
        }
    }
}
