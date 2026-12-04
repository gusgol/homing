package com.gusgol.homing.core.domain.search

import com.gusgol.homing.core.domain.FieldError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SearchValidationTest {
    @Test
    fun nameIsRequiredAndLimited() {
        assertEquals(FieldError.Required, SearchValidation.name("   "))
        assertEquals(FieldError.TooLong, SearchValidation.name("x".repeat(81)))
        assertNull(SearchValidation.name("  ${"x".repeat(80)}  "))
    }

    @Test
    fun descriptionIsOptionalAndLimited() {
        assertNull(SearchValidation.description(""))
        assertEquals(FieldError.TooLong, SearchValidation.description("x".repeat(501)))
    }

    @Test
    fun draftIsTrimmedAndBlankDescriptionBecomesNull() {
        assertEquals(SearchDraft("Next apartment", null), SearchValidation.draft("  Next apartment ", "   "))
        assertEquals(SearchDraft("A", "Near work"), SearchValidation.draft("A", " Near work "))
    }
}
