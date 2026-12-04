package com.gusgol.homing.core.domain.search

import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * A shared workspace for one property-hunting effort. It owns its listings: the same property in two
 * Searches is two independent records. Membership ([memberIds]) grants access to everything inside it.
 */
data class Search(
    val id: String,
    val name: String,
    val description: String?,
    val ownerId: String,
    val memberIds: List<String>,
    /** Null only while a local write waits for the server timestamp. */
    val createdAt: Instant?,
    val updatedAt: Instant?,
)

/** Validated user input for creating or editing a Search (see [SearchValidation]). */
data class SearchDraft(
    val name: String,
    val description: String?,
)

interface SearchRepository {
    /**
     * Searches [uid] belongs to, most recently updated first. Emits again on every change, including
     * offline edits; fails with [com.gusgol.homing.core.domain.DataException].
     */
    fun searchesFor(uid: String): Flow<List<Search>>

    /** One Search, or null if it does not exist or the caller is not a member. */
    fun search(searchId: String): Flow<Search?>

    /** Creates a Search with [owner] as its owner and only member. Returns the new Search id. */
    suspend fun create(
        owner: AuthUser,
        draft: SearchDraft,
    ): Outcome<String>

    suspend fun update(
        searchId: String,
        draft: SearchDraft,
    ): Outcome<Unit>
}
