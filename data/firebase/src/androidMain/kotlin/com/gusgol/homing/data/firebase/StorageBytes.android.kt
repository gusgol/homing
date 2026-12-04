package com.gusgol.homing.data.firebase

import dev.gitlive.firebase.storage.Data

internal actual fun ByteArray.toStorageData(): Data = Data(this)

internal actual fun Data.toByteArray(): ByteArray = data

internal actual fun Throwable.storageErrorCode(): Int? =
    (this as? com.google.firebase.storage.StorageException)?.errorCode
