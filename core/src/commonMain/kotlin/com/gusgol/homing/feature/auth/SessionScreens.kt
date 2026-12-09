package com.gusgol.homing.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gusgol.homing.core.designsystem.component.PrimaryActionButton
import com.gusgol.homing.core.designsystem.component.SecondaryActionButton
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.profile_setup_failed_body
import com.gusgol.homing.resources.profile_setup_failed_title
import com.gusgol.homing.resources.profile_setup_retry
import com.gusgol.homing.resources.profile_sign_out
import com.gusgol.homing.resources.session_loading
import com.gusgol.homing.ui.components.HomingWordmark
import org.jetbrains.compose.resources.stringResource

/** Shown while the session is restored or verified. Bounded by timeouts in AuthSession. */
@Composable
fun SessionLoadingScreen(modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.session_loading)
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .safeDrawingPadding(),
        verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterLg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HomingWordmark()
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = label })
    }
}

/** Recoverable error: signed in, but the profile could not be created. */
@Composable
fun ProfileSetupFailedScreen(
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HomingTheme.spacing
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .safeDrawingPadding()
                .padding(horizontal = spacing.pageMargin),
        verticalArrangement = Arrangement.spacedBy(spacing.gutterMd, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.gutterMd),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(Res.string.profile_setup_failed_title),
                style = MaterialTheme.typography.headlineMedium,
                // Not inside a Surface, so the default content color would be black on the dark theme.
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(Res.string.profile_setup_failed_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = spacing.gutterSm),
            )
            PrimaryActionButton(text = stringResource(Res.string.profile_setup_retry), onClick = onRetry)
            SecondaryActionButton(text = stringResource(Res.string.profile_sign_out), onClick = onSignOut)
        }
    }
}
