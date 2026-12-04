package com.gusgol.homing.data.firebase

import com.gusgol.homing.core.domain.DataError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchMappingTest {
    @Test
    fun generatedIdsLookLikeFirestoreAutoIds() {
        val ids = List(200) { newDocumentId() }
        assertTrue(ids.all { it.length == 20 && it.all(Char::isLetterOrDigit) })
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun nonFirestoreErrorsMapToUnknown() {
        assertEquals(DataError.Unknown, IllegalStateException("boom").toDataError())
    }
}
