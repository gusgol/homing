package com.gusgol.homing.navigation

import com.gusgol.homing.core.domain.listing.CapturedUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Text shared into Homing from another app (Android share sheet, iOS share extension). Held until a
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
}
