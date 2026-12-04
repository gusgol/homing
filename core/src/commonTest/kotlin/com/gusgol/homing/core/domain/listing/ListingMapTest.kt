package com.gusgol.homing.core.domain.listing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListingMapTest {
    private fun at(
        id: String,
        lat: Double?,
        lon: Double?,
    ) = listing(id, facts = ListingFacts(location = if (lat != null && lon != null) GeoPoint(lat, lon) else null))

    @Test
    fun onlyStatedInRangeCoordinatesAreMappable() {
        assertTrue(GeoPoint(-23.5614, -46.6559).isMappable())
        assertFalse(GeoPoint(0.0, 0.0).isMappable())
        assertFalse(GeoPoint(91.0, 10.0).isMappable())
        assertFalse(GeoPoint(10.0, -181.0).isMappable())
        assertFalse(GeoPoint(Double.NaN, 10.0).isMappable())
    }

    @Test
    fun listingsWithoutUsableCoordinatesStayOffTheMapButAreCounted() {
        val projection =
            mapProjection(listOf(at("a", -23.56, -46.65), at("none", null, null), at("zero", 0.0, 0.0)))
        assertEquals(listOf("a"), projection.pins.map { it.key })
        assertEquals(listOf("none", "zero"), projection.unlocated.map { it.id })
    }

    @Test
    fun everyListingEndsUpExactlyOnce() {
        val listings = listOf(at("a", -23.56, -46.65), at("b", -22.90, -43.17), at("c", null, null))
        val projection = mapProjection(listings)
        val shown = projection.pins.flatMap { it.listings } + projection.unlocated
        assertEquals(listings.map { it.id }.sorted(), shown.map { it.id }.sorted())
    }

    @Test
    fun listingsInTheSameBuildingShareOneMarkerAtTheFirstListingsOwnPoint() {
        // About 11 m apart: same pin. About 1 km away: its own pin.
        val projection =
            mapProjection(
                listOf(at("a", -23.56140, -46.65590), at("b", -23.56150, -46.65590), at("far", -23.5524, -46.6559)),
            )
        assertEquals(listOf(listOf("a", "b"), listOf("far")), projection.pins.map { pin -> pin.listings.map { it.id } })
        assertEquals(GeoPoint(-23.56140, -46.65590), projection.pins.first().position)
    }

    @Test
    fun selectionFindsThePinByKeyAndForgetsAPinThatIsGone() {
        val projection = mapProjection(listOf(at("a", -23.56, -46.65)))
        assertEquals("a", projection.pin("a")?.key)
        assertNull(projection.pin("deleted"))
        assertNull(projection.pin(null))
    }

    @Test
    fun distanceIsGreatCircle() {
        // São Paulo (Sé) to Rio (Centro): about 361 km.
        val km = metersBetween(GeoPoint(-23.5505, -46.6333), GeoPoint(-22.9068, -43.1729)) / 1000
        assertTrue(km in 358.0..364.0, "was $km")
    }
}
