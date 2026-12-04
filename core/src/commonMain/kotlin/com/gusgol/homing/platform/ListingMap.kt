package com.gusgol.homing.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.gusgol.homing.core.domain.listing.MapPin

/**
 * The platform map (Google Maps on Android, MapKit on iOS) with one marker per [MapPin]. It fits all
 * pins once, then leaves the camera to the user. Tapping a marker calls [onPinClick] with its key.
 */
@Composable
expect fun NativeListingMap(
    pins: List<MapPin>,
    selectedKey: String?,
    onPinClick: (String) -> Unit,
    modifier: Modifier = Modifier,
)

/** False when this build can't show a map, e.g. an Android build made without a Maps API key. */
@Composable
expect fun isListingMapAvailable(): Boolean
