package com.gusgol.homing.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

@OptIn(ExperimentalForeignApi::class)
actual fun secureRandomBytes(size: Int): ByteArray {
    val bytes = ByteArray(size)
    val status = bytes.usePinned { SecRandomCopyBytes(kSecRandomDefault, size.toULong(), it.addressOf(0)) }
    check(status == errSecSuccess) { "SecRandomCopyBytes failed: $status" }
    return bytes
}

@Composable
actual fun rememberTextSharing(): TextSharing =
    remember {
        object : TextSharing {
            override fun share(text: String) {
                val presenter = topViewController() ?: return
                val sheet = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
                // iPad presents the sheet as a popover, which needs an anchor.
                sheet.popoverPresentationController?.sourceView = presenter.view
                presenter.presentViewController(sheet, animated = true, completion = null)
            }

            override fun copy(text: String) {
                UIPasteboard.generalPasteboard.string = text
            }
        }
    }

@Suppress("DEPRECATION")
private fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}
