package com.gusgol.homing.core.domain

/** Why a data operation failed, independent of the backend. */
enum class DataError {
    /** No connection, or the backend did not answer in time. */
    Offline,

    /** The backend refused the operation (not a member, or the session ended). */
    PermissionDenied,

    NotFound,
    Unknown,
}

/** Thrown by repository flows so collectors can show an error state with a retry. */
class DataException(
    val error: DataError,
    cause: Throwable? = null,
) : Exception("Data operation failed: $error", cause)

/** Result of a one-shot data operation. */
sealed interface Outcome<out T> {
    data class Success<T>(
        val value: T,
    ) : Outcome<T>

    data class Failure(
        val error: DataError,
    ) : Outcome<Nothing>
}
