package com.gusgol.homing.navigation

import com.gusgol.homing.core.domain.search.InviteLink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Invite links opened from outside the app (deep links). Held until a signed-in screen can show them,
 * so a link opened while signed out still works after signing in.
 */
class PendingInvites {
    private val mutableLink = MutableStateFlow<InviteLink?>(null)
    val link: StateFlow<InviteLink?> = mutableLink.asStateFlow()

    /** Returns false (and keeps nothing) when [url] is not a well-formed invite link. */
    fun open(url: String?): Boolean {
        val parsed = url?.let(InviteLink::parse) ?: return false
        mutableLink.value = parsed
        return true
    }

    fun consume(link: InviteLink) {
        mutableLink.compareAndSet(link, null)
    }
}
