package com.gusgol.homing.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import com.gusgol.homing.core.domain.listing.MapPin
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.MapKit.MKAnnotationView
import platform.MapKit.MKCoordinateRegionMake
import platform.MapKit.MKCoordinateSpanMake
import platform.MapKit.MKMapView
import platform.MapKit.MKMapViewDelegateProtocol
import platform.MapKit.MKPointAnnotation
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun NativeListingMap(
    pins: List<MapPin>,
    selectedKey: String?,
    onPinClick: (String) -> Unit,
    modifier: Modifier,
) {
    val click by rememberUpdatedState(onPinClick)
    // MKMapView holds its delegate weakly; remember keeps it alive.
    val delegate = remember { PinDelegate { click(it) } }
    // Plain holder (not Compose state) so UIKitView.update never triggers redundant recompositions.
    val viewState = remember { MapViewState() }
    UIKitView(
        factory = { MKMapView().apply { this.delegate = delegate } },
        modifier = modifier,
        update = { map ->
            val snapshot =
                pins.map {
                    PinSnapshot(it.key, it.position.latitude, it.position.longitude, it.listings.size)
                }
            if (snapshot != viewState.shownPins) {
                map.removeAnnotations(map.annotations)
                map.addAnnotations(pins.map { it.toAnnotation() })
                viewState.shownPins = snapshot
            }
            if (!viewState.fitted && pins.isNotEmpty()) {
                // A region from the coordinates, not showAnnotations: the view may have no size yet.
                map.setRegion(regionFitting(pins), animated = false)
                viewState.fitted = true
            }
            val wanted = map.annotations.filterIsInstance<PinAnnotation>().firstOrNull { it.key == selectedKey }
            val selected = map.selectedAnnotations.filterIsInstance<PinAnnotation>()
            delegate.withoutCallbacks {
                selected.filter { it !== wanted }.forEach { map.deselectAnnotation(it, animated = true) }
                if (wanted != null && selected.none { it === wanted }) {
                    map.selectAnnotation(wanted, animated = true)
                }
            }
        },
    )
}

/** Smallest span shown, about 1 km, so a single pin isn't zoomed to the rooftop. */
private const val MIN_SPAN_DEGREES = 0.01

/** Valid MapKit latitude/longitude span bounds; wider spans throw NSInvalidArgumentException. */
private const val MAX_LATITUDE_DELTA = 180.0
private const val MAX_LONGITUDE_DELTA = 360.0

/** Room around the outermost pins (and under the overlays). */
private const val SPAN_MARGIN = 1.6

private data class PinSnapshot(
    val key: String,
    val latitude: Double,
    val longitude: Double,
    val count: Int,
)

private class MapViewState(
    var fitted: Boolean = false,
    var shownPins: List<PinSnapshot>? = null,
)

@OptIn(ExperimentalForeignApi::class)
private fun regionFitting(pins: List<MapPin>) =
    pins.map { it.position }.let { points ->
        val minLat = points.minOf { it.latitude }
        val maxLat = points.maxOf { it.latitude }
        val minLon = points.minOf { it.longitude }
        val maxLon = points.maxOf { it.longitude }
        MKCoordinateRegionMake(
            CLLocationCoordinate2DMake((minLat + maxLat) / 2, (minLon + maxLon) / 2),
            MKCoordinateSpanMake(
                ((maxLat - minLat) * SPAN_MARGIN).coerceIn(MIN_SPAN_DEGREES, MAX_LATITUDE_DELTA),
                ((maxLon - minLon) * SPAN_MARGIN).coerceIn(MIN_SPAN_DEGREES, MAX_LONGITUDE_DELTA),
            ),
        )
    }

@OptIn(ExperimentalForeignApi::class)
private fun MapPin.toAnnotation() =
    PinAnnotation(key).apply {
        setCoordinate(CLLocationCoordinate2DMake(position.latitude, position.longitude))
        // A count when several listings share the spot; the preview names them.
        if (listings.size > 1) setTitle(listings.size.toString())
    }

private class PinAnnotation(
    val key: String,
) : MKPointAnnotation()

private class PinDelegate(
    private val onSelect: (String) -> Unit,
) : NSObject(),
    MKMapViewDelegateProtocol {
    private var suppressCallbacks = false

    inline fun withoutCallbacks(block: () -> Unit) {
        suppressCallbacks = true
        try {
            block()
        } finally {
            suppressCallbacks = false
        }
    }

    @ObjCSignatureOverride
    override fun mapView(
        mapView: MKMapView,
        didSelectAnnotationView: MKAnnotationView,
    ) {
        if (suppressCallbacks) return
        (didSelectAnnotationView.annotation as? PinAnnotation)?.let { onSelect(it.key) }
    }
}

/** MapKit needs no key. */
@Composable
actual fun isListingMapAvailable(): Boolean = true
