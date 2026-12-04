package com.gusgol.homing.core.domain.listing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EvaluationTest {
    @Test
    fun ratingBoundsAndStatusFallback() {
        assertFalse(Rating.isValid(0))
        assertTrue(Rating.isValid(1))
        assertTrue(Rating.isValid(5))
        assertFalse(Rating.isValid(6))
        assertEquals(ListingStatus.New, ListingStatus.fromKey(null))
        assertEquals(ListingStatus.Visited, ListingStatus.fromKey("visited"))
    }

    @Test
    fun commentsAreBoundedAndOnlyTheirAuthorCanDelete() {
        assertNull(CommentValidation.normalize("  "))
        assertEquals("hello", CommentValidation.normalize(" hello "))
        assertNull(CommentValidation.normalize("x".repeat(2001)))
        val comment = Comment("c", "alice", "hello", null)
        assertTrue(comment.canBeDeletedBy("alice"))
        assertFalse(comment.canBeDeletedBy("bob"))
    }
}
