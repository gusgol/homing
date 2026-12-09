package com.gusgol.homing.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gusgol.homing.core.designsystem.component.SecondaryActionButton
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_retry
import com.gusgol.homing.resources.data_error_not_found
import com.gusgol.homing.resources.data_error_offline
import com.gusgol.homing.resources.data_error_permission
import com.gusgol.homing.resources.data_error_unknown
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal fun DataError.stringRes(): StringResource =
    when (this) {
        DataError.Offline -> Res.string.data_error_offline
        DataError.PermissionDenied -> Res.string.data_error_permission
        DataError.NotFound -> Res.string.data_error_not_found
        DataError.Unknown -> Res.string.data_error_unknown
    }

@Composable
internal fun DataError?.text(): String? = this?.let { stringResource(it.stringRes()) }

/** Centered progress for a whole screen or section. */
@Composable
internal fun LoadingContent(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Empty, error, and "missing" states: a tonal icon, a title, a body, and an optional action. Text is
 * announced politely, so a state that replaces content is not silent for screen readers.
 */
@Composable
internal fun MessageContent(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val spacing = HomingTheme.spacing
    Box(
        modifier = modifier.fillMaxSize().padding(horizontal = spacing.pageMargin),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier.widthIn(max = 420.dp).semantics(mergeDescendants = true) {
                    liveRegion =
                        LiveRegionMode.Polite
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.gutterSm),
        ) {
            if (icon != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.padding(bottom = spacing.gutterSm),
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.padding(spacing.gutterMd).size(28.dp))
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (action != null) Box(modifier = Modifier.padding(top = spacing.gutterMd)) { action() }
        }
    }
}

/** Error state with a retry button. */
@Composable
internal fun ErrorContent(
    title: String,
    error: DataError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MessageContent(
        title = title,
        body = stringResource(error.stringRes()),
        modifier = modifier,
        action = {
            SecondaryActionButton(
                text = stringResource(Res.string.common_retry),
                onClick = onRetry,
                modifier = Modifier.widthIn(min = 200.dp),
            )
        },
    )
}
