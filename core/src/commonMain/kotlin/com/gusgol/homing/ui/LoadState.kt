package com.gusgol.homing.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.DataException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** Loading, content, or error for a stream the user can retry. */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>

    data class Ready<T>(
        val value: T,
    ) : LoadState<T>

    data class Failed(
        val error: DataError,
    ) : LoadState<Nothing>
}

/** Turns a repository flow into retryable UI state. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T> ViewModel.retryableState(
    retries: MutableStateFlow<Int>,
    source: () -> Flow<T>,
): StateFlow<LoadState<T>> =
    retries
        .flatMapLatest {
            source()
                .map<T, LoadState<T>> { LoadState.Ready(it) }
                .onStart { emit(LoadState.Loading) }
                .catch { emit(LoadState.Failed((it as? DataException)?.error ?: DataError.Unknown)) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LoadState.Loading)
