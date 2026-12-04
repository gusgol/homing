package com.gusgol.homing.core.domain.listing

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class ExtractionTest {
    private val start = Instant.fromEpochSeconds(1_000)

    private fun extraction(
        status: ExtractionStatus,
        attempt: Int = 1,
    ) = Extraction(status, attempt, null, start)

    @Test
    fun finishedWithoutEverythingCanBeRetried() {
        assertTrue(extraction(ExtractionStatus.Failed).canRetry(start))
        assertTrue(extraction(ExtractionStatus.Partial).canRetry(start))
        assertFalse(extraction(ExtractionStatus.Done).canRetry(start))
    }

    @Test
    fun runningCanOnlyBeRetriedOnceStuck() {
        val running = extraction(ExtractionStatus.Processing)
        assertFalse(running.canRetry(start + 119.seconds))
        assertTrue(running.canRetry(start + Extraction.STUCK_AFTER))
        assertFalse(Extraction(ExtractionStatus.Pending, 1, null, null).canRetry(start + 1_000.seconds))
    }

    @Test
    fun attemptsAreBounded() {
        assertFalse(extraction(ExtractionStatus.Failed, attempt = Extraction.MAX_ATTEMPT).canRetry(start))
    }

    @Test
    fun editedFactsHaveNoAutomaticSource() {
        val listing =
            listing(
                "l1",
                provenance = mapOf(FactField.Price to FactSource.Structured, FactField.Area to FactSource.Text),
                edited = setOf(FactField.Area),
            )
        kotlin.test.assertEquals(FactSource.Structured, listing.sourceOf(FactField.Price))
        kotlin.test.assertNull(listing.sourceOf(FactField.Area))
    }

    @Test
    fun onlyWhoAddedAListingOrTheSearchOwnerMayDeleteIt() {
        val byBob = listing("l1", capturedBy = "bob")
        assertTrue(byBob.canBeDeletedBy("bob", searchOwnerId = "alice"))
        assertTrue(byBob.canBeDeletedBy("alice", searchOwnerId = "alice"))
        assertFalse(byBob.canBeDeletedBy("carol", searchOwnerId = "alice"))
        // Unknown owner (Search not loaded): only the author.
        assertFalse(byBob.canBeDeletedBy("alice", searchOwnerId = null))
    }
}
