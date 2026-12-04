package com.gusgol.homing.core.domain.search

import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.DataException
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.auth.AuthUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

/** In-memory Searches with the same membership semantics as the Security Rules. */
class FakeSearchRepository : SearchRepository {
    private val store = MutableStateFlow<Map<String, Search>>(emptyMap())
    private var nextId = 1

    /** When set, reads fail with this error. */
    var readError: DataError? = null

    /** When set, writes fail with this error. */
    var writeError: DataError? = null
    val writes = mutableListOf<String>()

    fun seed(vararg searches: Search) {
        store.value = store.value + searches.associateBy { it.id }
    }

    override fun searchesFor(uid: String): Flow<List<Search>> =
        store.map { all ->
            readError?.let { throw DataException(it) }
            all.values.filter { uid in it.memberIds }.sortedByDescending { it.updatedAt }
        }

    override fun search(searchId: String): Flow<Search?> =
        store.map { all ->
            readError?.let { throw DataException(it) }
            all[searchId]
        }

    override suspend fun create(
        owner: AuthUser,
        draft: SearchDraft,
    ): Outcome<String> {
        writes += "create:${draft.name}"
        writeError?.let { return Outcome.Failure(it) }
        val id = "s${nextId++}"
        seed(Search(id, draft.name, draft.description, owner.uid, listOf(owner.uid), NOW, NOW))
        return Outcome.Success(id)
    }

    override suspend fun update(
        searchId: String,
        draft: SearchDraft,
    ): Outcome<Unit> {
        writes += "update:$searchId:${draft.name}"
        writeError?.let { return Outcome.Failure(it) }
        val existing = store.value[searchId] ?: return Outcome.Failure(DataError.NotFound)
        seed(existing.copy(name = draft.name, description = draft.description))
        return Outcome.Success(Unit)
    }

    companion object {
        val NOW = Instant.fromEpochSeconds(1_800_000_000)
    }
}

fun search(
    id: String,
    vararg members: String,
    name: String = "Search $id",
    updatedAt: Instant = FakeSearchRepository.NOW,
) = Search(id, name, null, members.first(), members.toList(), updatedAt, updatedAt)
