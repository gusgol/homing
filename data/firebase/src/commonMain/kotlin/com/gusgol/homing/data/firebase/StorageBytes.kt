package com.gusgol.homing.data.firebase

import dev.gitlive.firebase.storage.Data

internal expect fun ByteArray.toStorageData(): Data

internal expect fun Data.toByteArray(): ByteArray

/** The Firebase Storage error code (same numbers on both platforms, e.g. -13021 unauthorized), if any. */
internal expect fun Throwable.storageErrorCode(): Int?

internal fun Throwable.toStorageDataError(): com.gusgol.homing.core.domain.DataError =
    when (storageErrorCode()) {
        -13020, -13021 -> com.gusgol.homing.core.domain.DataError.PermissionDenied
        -13010 -> com.gusgol.homing.core.domain.DataError.NotFound
        -13030 -> com.gusgol.homing.core.domain.DataError.Offline
        else -> com.gusgol.homing.core.domain.DataError.Unknown
    }
