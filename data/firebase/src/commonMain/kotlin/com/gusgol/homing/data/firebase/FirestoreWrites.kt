package com.gusgol.homing.data.firebase

import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.Outcome
import dev.gitlive.firebase.firestore.FirebaseFirestoreException
import dev.gitlive.firebase.firestore.FirestoreExceptionCode
import dev.gitlive.firebase.firestore.code
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

private val WRITE_ACK_TIMEOUT = 8.seconds

/**
 * Runs a Firestore write. Firestore applies it to the local cache at once and listeners update
 * immediately, but the call only returns once the server acknowledges, which never happens offline.
 *
 * - Optimistic writes ([requireAck] false): after a short wait the write is reported as done; it syncs
 *   later and the UI already shows it.
 * - Writes whose result matters elsewhere ([requireAck] true: invitations, joining) fail as
 *   [DataError.Offline] instead, so the UI never claims something the server may still reject.
 */
internal suspend fun <T> firestoreWrite(
    block: suspend () -> Unit,
    requireAck: Boolean = false,
    result: () -> T,
): Outcome<T> =
    try {
        withTimeout(WRITE_ACK_TIMEOUT) { block() }
        Outcome.Success(result())
    } catch (e: TimeoutCancellationException) {
        if (requireAck) Outcome.Failure(DataError.Offline) else Outcome.Success(result())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Outcome.Failure(e.toDataError())
    }

internal fun Throwable.toDataError(): DataError =
    when ((this as? FirebaseFirestoreException)?.code) {
        FirestoreExceptionCode.UNAVAILABLE, FirestoreExceptionCode.DEADLINE_EXCEEDED -> DataError.Offline
        FirestoreExceptionCode.PERMISSION_DENIED, FirestoreExceptionCode.UNAUTHENTICATED -> DataError.PermissionDenied
        FirestoreExceptionCode.NOT_FOUND -> DataError.NotFound
        else -> DataError.Unknown
    }
