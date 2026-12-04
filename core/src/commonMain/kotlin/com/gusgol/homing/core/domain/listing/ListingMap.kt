package com.gusgol.homing.core.domain.listing

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Whether the map may show this point. Coordinates are only stored when a source states them (never
 * geocoded or guessed), but a source can still state nonsense: out-of-range values, or 0,0, a common
 * "no location" placeholder in the Atlantic.
 */
fun GeoPoint.isMappable(): Boolean =
    latitude.isFinite() &&
        longitude.isFinite() &&
        latitude in -90.0..90.0 &&
        longitude in -180.0..180.0 &&
        !(latitude == 0.0 && longitude == 0.0)

/** One marker: listings at (nearly) the same place, such as units in one building. Never empty. */
data class MapPin(
    /** The first listing's own coordinates; never an average, so no new location is invented. */
    val position: GeoPoint,
    val listings: List<Listing>,
) {
    /** Stable while the pin's first listing stays. */
    val key: String get() = listings.first().id
}

/** The map view of a Search's listings: the same collection as the list, split by whether it can be placed. */
data class MapProjection(
    val pins: List<MapPin>,
    /** Listings without usable coordinates; they stay in the list view. */
    val unlocated: List<Listing>,
) {
    fun pin(key: String?): MapPin? = key?.let { k -> pins.firstOrNull { it.key == k } }
}

/**
 * Splits [listings] into map pins and unlocated listings, keeping their order. Listings within
 * [mergeWithinMeters] of a pin join it, so overlapping markers become one marker with a count.
 */
fun mapProjection(
    listings: List<Listing>,
    mergeWithinMeters: Double = SAME_PLACE_METERS,
): MapProjection {
    val pins = mutableListOf<MutableList<Listing>>()
    val unlocated = mutableListOf<Listing>()
    for (listing in listings) {
        val point = listing.facts.location?.takeIf { it.isMappable() }
        if (point == null) {
            unlocated += listing
            continue
        }
        val near = pins.firstOrNull { metersBetween(it.first().facts.location!!, point) <= mergeWithinMeters }
        if (near != null) near += listing else pins += mutableListOf(listing)
    }
    return MapProjection(pins.map { MapPin(it.first().facts.location!!, it.toList()) }, unlocated)
}

/** Listings this close share a marker: about one building. */
const val SAME_PLACE_METERS = 25.0

private const val EARTH_RADIUS_METERS = 6_371_000.0

/** Great-circle distance (haversine). */
internal fun metersBetween(
    a: GeoPoint,
    b: GeoPoint,
): Double {
    val lat1 = a.latitude.toRadians()
    val lat2 = b.latitude.toRadians()
    val dLat = lat2 - lat1
    val dLon = (b.longitude - a.longitude).toRadians()
    val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

private fun Double.toRadians() = this * kotlin.math.PI / 180.0
