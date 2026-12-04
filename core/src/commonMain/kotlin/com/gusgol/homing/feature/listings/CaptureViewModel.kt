package com.gusgol.homing.feature.listings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.listing.CapturedUrl
import com.gusgol.homing.core.domain.listing.ListingRepository
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.core.domain.search.SearchRepository
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.retryableState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CaptureUiState(
    /** Null when the Search is already known (adding from inside a Search). */
    val selectedSearchId: String? = null,
    val linkError: FieldError? = null,
    val searchError: FieldError? = null,
    val submitting: Boolean = false,
    val error: DataError? = null,
    val saved: SavedCapture? = null,
)

data class SavedCapture(
    val searchId: String,
    val listingId: String,
)

/**
 * Captures a listing URL. From inside a Search ([presetSearchId]) or from the share sheet, where the
 * person picks the Search; [sharedText] is the whole shared message, the link is found inside it.
 */
class CaptureViewModel(
    private val user: AuthUser,
    private val presetSearchId: String?,
    sharedText: String?,
    searches: SearchRepository,
    private val listings: ListingRepository,
) : ViewModel() {
    val link = TextFieldState(sharedText.orEmpty())
    val choosesSearch: Boolean = presetSearchId == null

    private val retries = MutableStateFlow(0)

    /** The Searches to choose from; empty when [choosesSearch] is false. */
    val searches: StateFlow<LoadState<List<Search>>> =
        retryableState(retries) { if (choosesSearch) searches.searchesFor(user.uid) else flowOf(emptyList()) }

    private val mutableState = MutableStateFlow(CaptureUiState(selectedSearchId = presetSearchId))
    val state: StateFlow<CaptureUiState> = mutableState.asStateFlow()

    fun retry() = retries.update { it + 1 }

    fun onLinkEdited() = mutableState.update { it.copy(linkError = null, error = null) }

    fun select(searchId: String) = mutableState.update { it.copy(selectedSearchId = searchId, searchError = null) }

    fun submit() {
        val current = mutableState.value
        if (current.submitting) return
        val parsed = CapturedUrl.parse(link.text.toString())
        val linkError = (parsed as? CapturedUrl.Result.Invalid)?.error
        val searchId = current.selectedSearchId ?: onlySearchId()
        val searchError = FieldError.Required.takeIf { searchId == null }
        if (linkError != null || searchError != null || searchId == null) {
            mutableState.update { it.copy(linkError = linkError, searchError = searchError) }
            return
        }
        val url = (parsed as CapturedUrl.Result.Valid).url
        mutableState.update { it.copy(submitting = true, error = null, selectedSearchId = searchId) }
        viewModelScope.launch {
            when (val result = listings.captureUrl(searchId, user, url)) {
                is Outcome.Success -> {
                    mutableState.update { it.copy(submitting = false, saved = SavedCapture(searchId, result.value)) }
                }

                is Outcome.Failure -> {
                    mutableState.update { it.copy(submitting = false, error = result.error) }
                }
            }
        }
    }

    /** With a single Search there is nothing to choose. */
    private fun onlySearchId(): String? = ((searches.value as? LoadState.Ready)?.value?.singleOrNull())?.id
}
