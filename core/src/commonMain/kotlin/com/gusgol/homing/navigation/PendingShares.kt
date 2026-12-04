package com.gusgol.homing.navigation

import com.gusgol.homing.core.domain.listing.CapturedUrl
import com.gusgol.homing.platform.MAX_SOURCE_IMAGE_BYTES
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/**
 * Text or an image shared into Homing from another app (Android share sheet, iOS share extension). Held until a
 * signed-in screen can capture it, so sharing while signed out still works after signing in.
 */
class PendingShares {
    private val mutableText = MutableStateFlow<String?>(null)
    val text: StateFlow<String?> = mutableText.asStateFlow()

    /**
     * Keeps any non-blank text; the capture screen finds the link in it, or explains why it can't be
     * used, so a bad share still gets visible feedback.
     */
    fun share(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        mutableText.value = text.take(CapturedUrl.MAX_LENGTH * 2)
        return true
    }

    fun consume(text: String) {
        mutableText.compareAndSet(text, null)
    }

    private val mutableImage = MutableStateFlow<ByteArray?>(null)

    /** A shared image as received (any format); the capture screen prepares it for upload. */
    val image: StateFlow<ByteArray?> = mutableImage.asStateFlow()

    fun shareImage(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.isEmpty() || bytes.size > MAX_SOURCE_IMAGE_BYTES) return false
        mutableImage.value = bytes
        return true
    }

    /** Hands the shared image to one capture screen, once. */
    fun takeImage(): ByteArray? = mutableImage.getAndUpdate { null }
}
