package com.gusgol.homing.ui.components

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.network.ktor3.KtorNetworkFetcherFactory

/**
 * Loads listing photos from the portals that published them. Registered explicitly so every platform
 * gets the network fetcher; only https URLs are ever requested (see [displayablePhotoUrls]).
 */
internal fun remotePhotoLoader(context: PlatformContext): ImageLoader =
    ImageLoader
        .Builder(context)
        .components { add(KtorNetworkFetcherFactory()) }
        .build()

/** Photo URLs safe to load in the app: https only, as extracted from the listing. */
internal fun displayablePhotoUrls(urls: List<String>): List<String> = urls.filter { it.startsWith("https://") }
