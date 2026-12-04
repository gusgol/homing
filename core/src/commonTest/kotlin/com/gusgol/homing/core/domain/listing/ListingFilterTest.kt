package com.gusgol.homing.core.domain.listing

import kotlin.test.Test
import kotlin.test.assertEquals

class ListingFilterTest {
    private val a =
        listing(
            "a",
            facts = ListingFacts(price = Money(200), areaM2 = 30.0, bedrooms = 2, location = GeoPoint(1.0, 2.0)),
        )
    private val b = listing("b", facts = ListingFacts(price = Money(100), areaM2 = 50.0, bedrooms = 1))
    private val missing = listing("missing", facts = ListingFacts(location = GeoPoint(0.0, 0.0)))
    private val all = listOf(a, b, missing)

    @Test fun composedFiltersAndMissingValues() {
        val filter = ListingFilter(minimumPrice = 150, maximumArea = 40.0, bedrooms = 2, hasLocation = true)
        assertEquals(listOf(a), filterListings(all, filter, emptyMap()))
        assertEquals(listOf(b, missing), filterListings(all, ListingFilter(hasLocation = false), emptyMap()))
        assertEquals(all, filterListings(all, ListingFilter(), emptyMap()))
    }

    @Test fun sortingPutsUnknownValuesLast() {
        assertEquals(listOf(b, a, missing), filterListings(all, ListingFilter(sort = ListingSort.Price), emptyMap()))
        assertEquals(listOf(a, b, missing), filterListings(all, ListingFilter(sort = ListingSort.Area), emptyMap()))
        assertEquals(
            listOf(b, a, missing),
            filterListings(
                all,
                ListingFilter(sort = ListingSort.Rating),
                mapOf(
                    "b" to 5,
                    "a" to 2,
                ),
            ),
        )
    }
}
