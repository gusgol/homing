package com.gusgol.homing.data.firebase

import dev.gitlive.firebase.storage.Data
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
internal actual fun ByteArray.toStorageData(): Data =
    Data(
        if (isEmpty()) {
            NSData()
        } else {
            usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
        },
    )

@OptIn(ExperimentalForeignApi::class)
internal actual fun Data.toByteArray(): ByteArray {
    val size = data.length.toInt()
    if (size == 0) return ByteArray(0)
    return ByteArray(size).apply { usePinned { memcpy(it.addressOf(0), data.bytes, data.length) } }
}

/** On iOS the SDK error only survives as the NSError description ("… Code=-13021 …"). */
internal actual fun Throwable.storageErrorCode(): Int? =
    Regex("""Code=(-?\d+)""")
        .find(message.orEmpty())
        ?.groupValues
        ?.get(1)
        ?.toIntOrNull()
