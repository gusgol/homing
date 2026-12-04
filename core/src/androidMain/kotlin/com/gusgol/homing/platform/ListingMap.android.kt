package com.gusgol.homing.platform

import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.gusgol.homing.core.domain.listing.GeoPoint
import com.gusgol.homing.core.domain.listing.MapPin

private const val SINGLE_PIN_ZOOM = 15f
private const val FIT_PADDING_PX = 160

@Composable
actual fun NativeListingMap(
    pins: List<MapPin>,
    selectedKey: String?,
    onPinClick: (String) -> Unit,
    modifier: Modifier,
) {
    val camera = rememberCameraPositionState()
    val click by rememberUpdatedState(onPinClick)
    var fitted by rememberSaveable { mutableStateOf(false) }
    GoogleMap(
        modifier = modifier,
        cameraPositionState = camera,
        uiSettings = MapUiSettings(mapToolbarEnabled = false, zoomControlsEnabled = false),
        onMapLoaded = {
            if (!fitted && pins.isNotEmpty()) {
                camera.move(fitAll(pins))
                fitted = true
            }
        },
    ) {
        pins.forEach { pin ->
            key(pin.key) {
                Marker(
                    state = rememberUpdatedMarkerState(pin.position.toLatLng()),
                    zIndex = if (pin.key == selectedKey) 1f else 0f,
                    icon =
                        if (pin.key == selectedKey) {
                            BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)
                        } else {
                            null
                        },
                    onClick = {
                        click(pin.key)
                        // Handled: no default info window or camera jump.
                        true
                    },
                )
            }
        }
    }
}

private fun MapPin.toLatLngPoint() = position.toLatLng()

private fun GeoPoint.toLatLng() = LatLng(latitude, longitude)

private fun fitAll(pins: List<MapPin>) =
    if (pins.size == 1) {
        CameraUpdateFactory.newLatLngZoom(pins.single().toLatLngPoint(), SINGLE_PIN_ZOOM)
    } else {
        val bounds = LatLngBounds.builder().apply { pins.forEach { include(it.toLatLngPoint()) } }.build()
        CameraUpdateFactory.newLatLngBounds(bounds, FIT_PADDING_PX)
    }

/** The key comes from local.properties or MAPS_API_KEY at build time and may be absent (README). */
@Composable
actual fun isListingMapAvailable(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val info = context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
        !info.metaData?.getString("com.google.android.geo.API_KEY").isNullOrBlank()
    }
}
