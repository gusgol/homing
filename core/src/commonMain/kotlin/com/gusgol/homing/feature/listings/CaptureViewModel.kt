package com.gusgol.homing.feature.listings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.listing.CapturedImage
import com.gusgol.homing.core.domain.listing.CapturedUrl
import com.gusgol.homing.core.domain.listing.ListingRepository
import com.gusgol.homing.core.domain.search.Search
import com.gusgol.homing.core.domain.search.SearchRepository
import com.gusgol.homing.platform.PickedImage
import com.gusgol.homing.platform.prepareJpeg
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.retryableState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Why a chosen image can't be used. */
enum class ImageProblem { Unreadable, TooLarge }

data class CaptureUiState(
    /** Null when the Search is already known (adding from inside a Search). */
    val selectedSearchId: String? = null,
    /** A screenshot or photo to capture instead of a link. */
    val image: CapturedImage? = null,
    val preparingImage: Boolean = false,
    val imageProblem: ImageProblem? = null,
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
 * Captures a listing from a URL or an image. From inside a Search ([presetSearchId]) or from the share
 * sheet, where the person picks the Search; [sharedText] is the whole shared message (the link is found
 * inside it) and [sharedImage] a shared image as received. [prepareImage] re-encodes images as JPEG.
 */
class CaptureViewModel(
    private val user: AuthUser,
    private val presetSearchId: String?,
    sharedText: String?,
    searches: SearchRepository,
    private val listings: ListingRepository,
    sharedImage: ByteArray? = null,
    private val prepareImage: suspend (ByteArray) -> ByteArray? = { prepareJpeg(it, CapturedImage.MAX_DIMENSION) },
) : ViewModel() {
    val link = TextFieldState(sharedText.orEmpty())
    val choosesSearch: Boolean = presetSearchId == null

    private val retries = MutableStateFlow(0)

    /** The Searches to choose from; empty when [choosesSearch] is false. */
    val searches: StateFlow<LoadState<List<Search>>> =
        retryableState(retries) { if (choosesSearch) searches.searchesFor(user.uid) else flowOf(emptyList()) }

    private val mutableState = MutableStateFlow(CaptureUiState(selectedSearchId = presetSearchId))
    val state: StateFlow<CaptureUiState> = mutableState.asStateFlow()

    init {
        sharedImage?.let { onImagePicked(PickedImage.Bytes(it)) }
    }

    fun retry() = retries.update { it + 1 }

    fun onImagePicked(picked: PickedImage) {
        when (picked) {
            PickedImage.Cancelled -> {
                return
            }

            PickedImage.Failed -> {
                mutableState.update { it.copy(imageProblem = ImageProblem.Unreadable) }
            }

            is PickedImage.Bytes -> {
                mutableState.update { it.copy(preparingImage = true, imageProblem = null, error = null) }
                viewModelScope.launch {
                    val jpeg = prepareImage(picked.bytes)
                    val result = jpeg?.let(CapturedImage::from)
                    mutableState.update {
                        when (result) {
                            is CapturedImage.Result.Valid -> {
                                it.copy(preparingImage = false, image = result.image, linkError = null)
                            }

                            is CapturedImage.Result.Invalid -> {
                                it.copy(
                                    preparingImage = false,
                                    imageProblem =
                                        if (result.problem == CapturedImage.Problem.TooLarge) {
                                            ImageProblem.TooLarge
                                        } else {
                                            ImageProblem.Unreadable
                                        },
                                )
                            }

                            null -> {
                                it.copy(preparingImage = false, imageProblem = ImageProblem.Unreadable)
                            }
                        }
                    }
                }
            }
        }
    }

    fun removeImage() = mutableState.update { it.copy(image = null, imageProblem = null, error = null) }

    fun onLinkEdited() = mutableState.update { it.copy(linkError = null, error = null) }

    fun select(searchId: String) = mutableState.update { it.copy(selectedSearchId = searchId, searchError = null) }

    fun submit() {
        val current = mutableState.value
        if (current.submitting || current.preparingImage) return
        current.image?.let { image ->
            submitImage(image, current)
            return
        }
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

    private fun submitImage(
        image: CapturedImage,
        current: CaptureUiState,
    ) {
        val searchId = current.selectedSearchId ?: onlySearchId()
        if (searchId == null) {
            mutableState.update { it.copy(searchError = FieldError.Required) }
            return
        }
        mutableState.update { it.copy(submitting = true, error = null, selectedSearchId = searchId) }
        viewModelScope.launch {
            val result = listings.captureImage(searchId, user, image)
            mutableState.update {
                when (result) {
                    is Outcome.Success -> it.copy(submitting = false, saved = SavedCapture(searchId, result.value))
                    is Outcome.Failure -> it.copy(submitting = false, error = result.error)
                }
            }
        }
    }

    /** With a single Search there is nothing to choose. */
    private fun onlySearchId(): String? = ((searches.value as? LoadState.Ready)?.value?.singleOrNull())?.id
}
