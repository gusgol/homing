package com.gusgol.homing.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
    var fitted by remember { mutableStateOf(false) }
    var shownKeys by remember { mutableStateOf<List<Pair<String, Int>>?>(null) }
    UIKitView(
        factory = { MKMapView().apply { this.delegate = delegate } },
        modifier = modifier,
        update = { map ->
            val keys = pins.map { it.key to it.listings.size }
            if (keys != shownKeys) {
                map.removeAnnotations(map.annotations)
                map.addAnnotations(pins.map { it.toAnnotation() })
                shownKeys = keys
            }
            if (!fitted && pins.isNotEmpty()) {
                // A region from the coordinates, not showAnnotations: the view may have no size yet.
                map.setRegion(regionFitting(pins), animated = false)
                fitted = true
            }
            val wanted = map.annotations.filterIsInstance<PinAnnotation>().firstOrNull { it.key == selectedKey }
            if (wanted != null &&
                map.selectedAnnotations.none { it === wanted }
            ) {
                map.selectAnnotation(wanted, animated = true)
            }
        },
    )
}

/** Smallest span shown, about 1 km, so a single pin isn't zoomed to the rooftop. */
private const val MIN_SPAN_DEGREES = 0.01

/** Room around the outermost pins (and under the overlays). */
private const val SPAN_MARGIN = 1.6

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
                maxOf((maxLat - minLat) * SPAN_MARGIN, MIN_SPAN_DEGREES),
                maxOf((maxLon - minLon) * SPAN_MARGIN, MIN_SPAN_DEGREES),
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
    @ObjCSignatureOverride
    override fun mapView(
        mapView: MKMapView,
        didSelectAnnotationView: MKAnnotationView,
    ) {
        (didSelectAnnotationView.annotation as? PinAnnotation)?.let { onSelect(it.key) }
    }
}

/** MapKit needs no key. */
@Composable
actual fun isListingMapAvailable(): Boolean = true
