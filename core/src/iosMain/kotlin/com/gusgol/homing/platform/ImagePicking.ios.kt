package com.gusgol.homing.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.create
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy
import kotlin.math.max

@Composable
actual fun rememberImagePicker(onResult: (PickedImage) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onResult)
    // The picker holds its delegate weakly; remember keeps it alive.
    val delegate = remember { PickerDelegate { callback.value(it) } }
    return {
        val configuration =
            PHPickerConfiguration().apply {
                filter = PHPickerFilter.imagesFilter
                selectionLimit = 1
            }
        val picker = PHPickerViewController(configuration = configuration)
        picker.delegate = delegate
        topViewController()?.presentViewController(picker, animated = true, completion = null)
    }
}

private class PickerDelegate(
    private val onResult: (PickedImage) -> Unit,
) : NSObject(),
    PHPickerViewControllerDelegateProtocol {
    override fun picker(
        picker: PHPickerViewController,
        didFinishPicking: List<*>,
    ) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val result = didFinishPicking.firstOrNull() as? PHPickerResult
        if (result == null) {
            onResult(PickedImage.Cancelled)
            return
        }
        result.itemProvider.loadDataRepresentationForTypeIdentifier("public.image") { data, _ ->
            val bytes = data?.takeIf { it.length.toInt() <= MAX_SOURCE_IMAGE_BYTES }?.toByteArray()
            dispatch_async(dispatch_get_main_queue()) {
                onResult(bytes?.let(PickedImage::Bytes) ?: PickedImage.Failed)
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}

@OptIn(ExperimentalForeignApi::class)
actual suspend fun prepareJpeg(
    bytes: ByteArray,
    maxDimension: Int,
): ByteArray? =
    withContext(Dispatchers.Default) {
        val image = UIImage.imageWithData(bytes.toNSData()) ?: return@withContext null
        val (width, height) = image.size.useContents { width to height }
        if (width <= 0.0 || height <= 0.0) return@withContext null
        val longSide = max(width, height)
        val scale = if (longSide > maxDimension) maxDimension / longSide else 1.0
        val target = CGSizeMake(width * scale, height * scale)
        val format = UIGraphicsImageRendererFormat.defaultFormat().apply { this.scale = 1.0 }
        // Drawing applies the image's orientation, so the JPEG comes out upright and without metadata.
        val rendered =
            UIGraphicsImageRenderer(size = target, format = format).imageWithActions { _ ->
                image.drawInRect(CGRectMake(0.0, 0.0, width * scale, height * scale))
            }
        UIImageJPEGRepresentation(rendered, JPEG_QUALITY)?.toByteArray()
    }

private const val JPEG_QUALITY = 0.85

@OptIn(ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
fun ByteArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

@OptIn(ExperimentalForeignApi::class)
fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    return ByteArray(size).apply { usePinned { memcpy(it.addressOf(0), bytes, length) } }
}
