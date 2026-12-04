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
private val ButtonHeight = 52.dp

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

/** Home glyph plus "Homing", as in the Stitch headers. */
@Composable
internal fun HomingWordmark(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs),
    ) {
        Icon(
            HomingIcons.Home,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(Res.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
internal fun HomingTextField(
    state: TextFieldState,
    onEdited: () -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: ImageVector,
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
    val colors =
        OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    val modifier =
        Modifier
            .fillMaxWidth()
            .then(if (contentType != null) Modifier.semantics { this.contentType = contentType } else Modifier)
    val keyboardOptions =
        KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction,
            autoCorrectEnabled = autoCorrect,
            capitalization = capitalization,
        )
    val onKeyboardAction = onImeAction?.let { action -> KeyboardActionHandler { action() } }
    // Runs on every user edit; used to clear stale errors without copying text into UI state.
    val editObserver = remember(onEdited) { InputTransformation { onEdited() } }
    val placeholderText: @Composable () -> Unit = { Text(placeholder) }
    val leading: @Composable () -> Unit = { Icon(leadingIcon, contentDescription = null) }
    val supporting: (@Composable () -> Unit)? =
        when {
            error != null -> {
                { Text(stringResource(error.stringRes())) }
            }

            hint != null -> {
                { Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }

            else -> {
                null
            }
        }

    Column(verticalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterXs)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            labelAction?.invoke()
        }
        if (password == null) {
            OutlinedTextField(
                state = state,
                modifier = modifier,
                enabled = enabled,
                lineLimits =
                    if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(3, 6),
                inputTransformation = editObserver,
                placeholder = placeholderText,
                leadingIcon = leading,
                isError = error != null,
                supportingText = supporting,
                keyboardOptions = keyboardOptions,
                onKeyboardAction = onKeyboardAction,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = colors,
            )
        } else {
            OutlinedSecureTextField(
                state = state,
                modifier = modifier,
                enabled = enabled,
                inputTransformation = editObserver,
                textObfuscationMode =
                    if (password.visible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
                placeholder = placeholderText,
                leadingIcon = leading,
                trailingIcon = { PasswordVisibilityButton(password) },
                isError = error != null,
                supportingText = supporting,
                keyboardOptions = keyboardOptions,
                onKeyboardAction = onKeyboardAction,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = colors,
            )
        }
    }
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

@Composable
internal fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    loading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = !loading,
        shape = CircleShape,
        modifier = modifier.fillMaxWidth().height(ButtonHeight),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
        } else {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun SecondaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().height(ButtonHeight),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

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
            shape = MaterialTheme.shapes.small,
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
