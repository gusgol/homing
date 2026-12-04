package com.gusgol.homing.platform

import androidx.compose.runtime.Composable

/** Bytes from the platform's cryptographically secure generator (invitation tokens). */
expect fun secureRandomBytes(size: Int): ByteArray

/** Native text sharing and copying, the small escape hatch Compose Multiplatform has no API for. */
interface TextSharing {
    /** Opens the system share sheet with [text]. */
    fun share(text: String)

    fun copy(text: String)
}

@Composable
expect fun rememberTextSharing(): TextSharing
