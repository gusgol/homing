package com.gusgol.homing.core.domain.listing

enum class ListingSort { Newest, Price, Area, Rating }

data class ListingFilter(
    val status: ListingStatus? = null,
    val minimumPrice: Long? = null,
    val maximumPrice: Long? = null,
    val minimumArea: Double? = null,
    val maximumArea: Double? = null,
    val bedrooms: Int? = null,
    val hasLocation: Boolean? = null,
    val sort: ListingSort = ListingSort.Newest,
    val query: String = "",
    val city: String? = null,
)

/** Filters compose with AND. Missing sort values are last; ties retain the feed order. */
fun filterListings(
    listings: List<Listing>,
    filter: ListingFilter,
    ratings: Map<String, Int>,
): List<Listing> {
    val query = filter.query.trim()
    val result =
        listings.filter { listing ->
            val facts = listing.facts
            (
                query.isEmpty() ||
                    listOfNotNull(facts.title, facts.address, facts.neighborhood, facts.city)
                        .any { it.contains(query, ignoreCase = true) }
            ) &&
                (filter.city == null || facts.city?.trim().equals(filter.city, ignoreCase = true)) &&
                (filter.status == null || listing.status == filter.status) &&
                (filter.minimumPrice == null || facts.price?.amountMinor?.let { it >= filter.minimumPrice } == true) &&
                (filter.maximumPrice == null || facts.price?.amountMinor?.let { it <= filter.maximumPrice } == true) &&
                (filter.minimumArea == null || facts.areaM2?.let { it >= filter.minimumArea } == true) &&
                (filter.maximumArea == null || facts.areaM2?.let { it <= filter.maximumArea } == true) &&
                (filter.bedrooms == null || facts.bedrooms?.let { it >= filter.bedrooms } == true) &&
                (filter.hasLocation == null || (facts.location?.isMappable() == true) == filter.hasLocation)
        }
    return when (filter.sort) {
        ListingSort.Newest -> result
        ListingSort.Price -> result.sortedWith(compareBy(nullsLast()) { it.facts.price?.amountMinor })
        ListingSort.Area -> result.sortedWith(compareBy(nullsLast()) { it.facts.areaM2 })
        ListingSort.Rating -> result.sortedWith(compareByDescending<Listing> { ratings[it.id] ?: 0 })
    }
}
