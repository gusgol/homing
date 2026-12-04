package com.gusgol.homing

import com.gusgol.homing.platform.toByteArray
import platform.Foundation.NSData

/** iOS entry point for an image handed over by the HomingShare extension. */
fun shareImageData(data: NSData): Boolean = shareImage(data.toByteArray())
