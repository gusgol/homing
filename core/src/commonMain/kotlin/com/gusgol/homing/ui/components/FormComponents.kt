package com.gusgol.homing.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gusgol.homing.core.designsystem.component.HomingFormField
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.app_name
import com.gusgol.homing.resources.auth_hide_password
import com.gusgol.homing.resources.auth_show_password
import com.gusgol.homing.resources.common_back
import org.jetbrains.compose.resources.stringResource

/** Forms stay a readable width on tablets (spec: centered column at >= 600dp). */
private val FormMaxWidth = 480.dp

/** Back button and wordmark over a title, body, and form column; the footer stays above the keyboard. */
@Composable
internal fun FormScaffold(
    title: String,
    body: String,
    onBack: () -> Unit,
    footer: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = HomingTheme.spacing
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(vertical = spacing.gutterSm),
                contentAlignment = Alignment.Center,
            ) { footer() }
        },
    ) { padding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    // Without this the keyboard inset is added on top of the footer's height.
                    .consumeWindowInsets(padding)
                    .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = FormMaxWidth)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = spacing.pageMargin, vertical = spacing.gutterMd),
            ) {
                FormTopBar(onBack)
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier =
                        Modifier
                            .padding(top = spacing.gutterXl)
                            .semantics { heading() },
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = spacing.gutterSm, bottom = spacing.gutterLg),
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.gutterMd), content = content)
            }
        }
    }
}

@Composable
private fun FormTopBar(onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        OutlinedIconButton(
            onClick = onBack,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Icon(HomingIcons.ArrowBack, contentDescription = stringResource(Res.string.common_back))
        }
        HomingWordmark()
    }
}

@Composable
internal fun HomingWordmark(modifier: Modifier = Modifier) {
    com.gusgol.homing.core.designsystem.component
        .HomingWordmark(stringResource(Res.string.app_name), modifier)
}

@Composable
internal fun HomingTextField(
    state: TextFieldState,
    onEdited: () -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: ImageVector? = null,
    error: FieldError?,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    /** Autofill hint; null for fields autofill has no type for. */
    contentType: ContentType? = null,
    /** Runs on the keyboard action; null keeps the default (for example, Next moves focus). */
    onImeAction: (() -> Unit)? = null,
    enabled: Boolean = true,
    password: PasswordToggle? = null,
    labelAction: (@Composable () -> Unit)? = null,
    /** Multi-line fields grow to a few lines; the keyboard action then inserts nothing special. */
    singleLine: Boolean = true,
    /** Off by default: credentials and emails must not be "corrected". */
    autoCorrect: Boolean = false,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    /** A quiet line under the field (for example, where its value came from); errors take its place. */
    hint: String? = null,
) {
    HomingFormField(
        state = state,
        onEdited = onEdited,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        error = error?.let { stringResource(it.stringRes()) },
        keyboardType = keyboardType,
        imeAction = imeAction,
        contentType = contentType,
        onImeAction = onImeAction,
        enabled = enabled,
        passwordVisible = password?.visible,
        trailingIcon = password?.let { { PasswordVisibilityButton(it) } },
        labelAction = labelAction,
        singleLine = singleLine,
        autoCorrect = autoCorrect,
        capitalization = capitalization,
        hint = hint,
    )
}

@Composable
private fun PasswordVisibilityButton(toggle: PasswordToggle) {
    val description = if (toggle.visible) Res.string.auth_hide_password else Res.string.auth_show_password
    IconButton(onClick = toggle.onToggle) {
        Icon(
            if (toggle.visible) HomingIcons.VisibilityOff else HomingIcons.Visibility,
            contentDescription = stringResource(description),
        )
    }
}

internal class PasswordToggle(
    val visible: Boolean,
    val onToggle: () -> Unit,
)

/** Announced to screen readers; fades with the state-change motion token. */
@Composable
internal fun MessageBanner(
    message: String?,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = HomingTheme.motion
    // Keep showing the last message while the banner fades out.
    var shown by remember { mutableStateOf(message.orEmpty()) }
    if (message != null) shown = message
    val colors = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(motion.stateChange()),
        exit = fadeOut(motion.stateChange()),
        modifier = modifier,
    ) {
        Surface(
            color = if (isError) colors.errorContainer else colors.secondaryContainer,
            contentColor = if (isError) colors.onErrorContainer else colors.onSecondaryContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = shown,
                style = MaterialTheme.typography.bodyMedium,
                modifier =
                    Modifier
                        .padding(HomingTheme.spacing.gutterMd)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
