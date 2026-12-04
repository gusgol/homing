package com.gusgol.homing.ui.components

import androidx.compose.runtime.Composable
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.ago_days
import com.gusgol.homing.resources.ago_hours
import com.gusgol.homing.resources.ago_just_now
import com.gusgol.homing.resources.ago_minutes
import com.gusgol.homing.resources.updated_days_ago
import com.gusgol.homing.resources.updated_hours_ago
import com.gusgol.homing.resources.updated_just_now
import com.gusgol.homing.resources.updated_minutes_ago
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Instant

/** How long ago, in the unit the label uses. */
internal sealed interface Elapsed {
    data object JustNow : Elapsed

    data class Minutes(
        val count: Int,
    ) : Elapsed

    data class Hours(
        val count: Int,
    ) : Elapsed

    data class Days(
        val count: Int,
    ) : Elapsed
}

internal fun elapsed(duration: Duration): Elapsed =
    when {
        duration.inWholeMinutes < 1 -> Elapsed.JustNow
        duration.inWholeHours < 1 -> Elapsed.Minutes(duration.inWholeMinutes.toInt())
        duration.inWholeDays < 1 -> Elapsed.Hours(duration.inWholeHours.toInt())
        else -> Elapsed.Days(duration.inWholeDays.toInt())
    }

/** "Atualizada há 2 horas". A missing timestamp (a write not yet confirmed) reads as just now. */
@Composable
internal fun updatedAgo(
    updatedAt: Instant?,
    now: Instant,
): String =
    when (
        val value =
            elapsed(
                if (updatedAt ==
                    null
                ) {
                    Duration.ZERO
                } else {
                    (now - updatedAt).coerceAtLeast(Duration.ZERO)
                },
            )
    ) {
        Elapsed.JustNow -> stringResource(Res.string.updated_just_now)
        is Elapsed.Minutes -> pluralStringResource(Res.plurals.updated_minutes_ago, value.count, value.count)
        is Elapsed.Hours -> pluralStringResource(Res.plurals.updated_hours_ago, value.count, value.count)
        is Elapsed.Days -> pluralStringResource(Res.plurals.updated_days_ago, value.count, value.count)
    }

/** "há 2 horas", to complete a sentence such as "Adicionado por Ana, há 2 horas". */
@Composable
internal fun timeAgo(
    at: Instant?,
    now: Instant,
): String =
    when (val value = elapsed(if (at == null) Duration.ZERO else (now - at).coerceAtLeast(Duration.ZERO))) {
        Elapsed.JustNow -> stringResource(Res.string.ago_just_now)
        is Elapsed.Minutes -> pluralStringResource(Res.plurals.ago_minutes, value.count, value.count)
        is Elapsed.Hours -> pluralStringResource(Res.plurals.ago_hours, value.count, value.count)
        is Elapsed.Days -> pluralStringResource(Res.plurals.ago_days, value.count, value.count)
    }
