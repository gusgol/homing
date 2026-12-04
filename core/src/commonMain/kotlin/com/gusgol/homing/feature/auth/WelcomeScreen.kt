package com.gusgol.homing.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.session_expired
import com.gusgol.homing.resources.welcome_body
import com.gusgol.homing.resources.welcome_get_started
import com.gusgol.homing.resources.welcome_have_account
import com.gusgol.homing.resources.welcome_title
import com.gusgol.homing.ui.components.HomingWordmark
import com.gusgol.homing.ui.components.MessageBanner
import com.gusgol.homing.ui.components.PrimaryActionButton
import com.gusgol.homing.ui.components.SecondaryActionButton
import org.jetbrains.compose.resources.stringResource

private val FormMaxWidth = 480.dp

/** Stitch A1. The hero uses a tonal panel until a licensed interior photo is added to the project. */
@Composable
fun WelcomeScreen(
    sessionExpired: Boolean,
    onGetStarted: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HomingTheme.spacing
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = FormMaxWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.pageMargin, vertical = spacing.gutterMd),
        ) {
            Hero(modifier = Modifier.fillMaxWidth().weight(1f, fill = false))
            MessageBanner(
                message = if (sessionExpired) stringResource(Res.string.session_expired) else null,
                isError = false,
                modifier = Modifier.padding(top = spacing.gutterLg),
            )
            Text(
                text = stringResource(Res.string.welcome_title),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
                        .padding(top = spacing.gutterXl)
                        .semantics { heading() },
            )
            Text(
                text = stringResource(Res.string.welcome_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.gutterMd, bottom = spacing.gutterXl),
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.gutterSm)) {
                PrimaryActionButton(text = stringResource(Res.string.welcome_get_started), onClick = onGetStarted)
                SecondaryActionButton(text = stringResource(Res.string.welcome_have_account), onClick = onSignIn)
            }
        }
    }
}

@Composable
private fun Hero(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(HomingTheme.spacing.gutterMd)) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.align(Alignment.TopStart),
            ) {
                HomingWordmark(
                    modifier =
                        Modifier.padding(
                            horizontal = HomingTheme.spacing.gutterMd,
                            vertical = HomingTheme.spacing.gutterSm,
                        ),
                )
            }
            Icon(
                HomingIcons.Home,
                contentDescription = null,
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .padding(vertical = HomingTheme.spacing.section * 2)
                        .size(96.dp),
            )
        }
    }
}

@Preview
@Composable
private fun WelcomeScreenPreview() {
    HomingTheme { WelcomeScreen(sessionExpired = false, onGetStarted = {}, onSignIn = {}) }
}
