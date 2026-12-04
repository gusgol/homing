package com.gusgol.homing.platform

import androidx.compose.runtime.Composable

/** What came back from the system photo picker: the file's bytes as stored, or nothing. */
sealed interface PickedImage {
    class Bytes(
        val bytes: ByteArray,
    ) : PickedImage

    /** The person closed the picker without choosing. */
    data object Cancelled : PickedImage

    /** The file could not be read (e.g. an iCloud photo that failed to download). */
    data object Failed : PickedImage
}

/**
 * The system photo picker (Android Photo Picker, iOS PHPicker). Neither needs a permission: the person
 * chooses one image and only that image is shared with the app.
 */
@Composable
expect fun rememberImagePicker(onResult: (PickedImage) -> Unit): () -> Unit

/** The largest file we try to decode, before downscaling; bigger files are refused to protect memory. */
const val MAX_SOURCE_IMAGE_BYTES = 40 * 1024 * 1024

/**
 * Decodes an image (any format the platform reads: JPEG, PNG, HEIC, WebP…), applies its orientation,
 * scales it to at most [maxDimension] px on the long side and re-encodes it as JPEG, dropping metadata
 * such as GPS location. Returns null when the bytes aren't a readable image.
 */
expect suspend fun prepareJpeg(
    bytes: ByteArray,
    maxDimension: Int,
): ByteArray?
