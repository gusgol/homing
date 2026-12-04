package com.gusgol.homing.feature.listings

import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingRepository
import com.gusgol.homing.core.domain.listing.SourceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The original screenshot or photo of an image listing. */
sealed interface SourceImage {
    data object None : SourceImage

    data object Loading : SourceImage

    class Loaded(
        val bytes: ByteArray,
    ) : SourceImage

    data object Failed : SourceImage
}

/** Loads the original image of an image listing for display; nothing for URL listings. */
internal class SourceImageLoader(
    private val scope: CoroutineScope,
    private val listings: ListingRepository,
) {
    private val mutableState = MutableStateFlow<SourceImage>(SourceImage.None)
    val state: StateFlow<SourceImage> = mutableState.asStateFlow()

    /** Loads the image the first time the listing arrives; later updates of the listing don't reload it. */
    fun loadOnce(listing: Listing) {
        if (mutableState.value == SourceImage.None) load(listing)
    }

    /** Loads (or, after a failure, reloads) the image. */
    fun load(listing: Listing) {
        if (listing.source.type != SourceType.Image || mutableState.value == SourceImage.Loading) return
        mutableState.value = SourceImage.Loading
        scope.launch {
            mutableState.value =
                when (val result = listings.sourceImage(listing)) {
                    is Outcome.Success -> SourceImage.Loaded(result.value)
                    is Outcome.Failure -> SourceImage.Failed
                }
        }
    }
}
