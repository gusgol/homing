package com.gusgol.homing.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.gusgol.homing.core.designsystem.theme.HomingTheme

@Composable
fun HomingFormField(
    state: TextFieldState,
    onEdited: () -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: ImageVector? = null,
    error: String?,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    /** Autofill hint; null for fields autofill has no type for. */
    contentType: ContentType? = null,
    /** Runs on the keyboard action; null keeps the default (for example, Next moves focus). */
    onImeAction: (() -> Unit)? = null,
    enabled: Boolean = true,
    passwordVisible: Boolean? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    labelAction: (@Composable () -> Unit)? = null,
    /** Multi-line fields grow to a few lines; the keyboard action then inserts nothing special. */
    singleLine: Boolean = true,
    /** Off by default: credentials and emails must not be "corrected". */
    autoCorrect: Boolean = false,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    /** A quiet line under the field (for example, where its value came from); errors take its place. */
    hint: String? = null,
) {
    val spacing = HomingTheme.spacing
    val fieldPadding = PaddingValues(horizontal = spacing.gutterMd, vertical = spacing.gutterSm)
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
            .semantics { contentDescription = label }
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
    val placeholderText: @Composable () -> Unit = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) }
    val leading: (@Composable () -> Unit)? = leadingIcon?.let { { Icon(it, contentDescription = null) } }
    val supporting: (@Composable () -> Unit)? =
        when {
            error != null -> {
                { Text(error) }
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
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            labelAction?.invoke()
        }
        if (passwordVisible == null) {
            OutlinedTextField(
                state = state,
                modifier = modifier,
                enabled = enabled,
                lineLimits =
                    if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(3, 6),
                inputTransformation = editObserver,
                placeholder = placeholderText,
                contentPadding = fieldPadding,
                leadingIcon = leading,
                isError = error != null,
                supportingText = supporting,
                keyboardOptions = keyboardOptions,
                onKeyboardAction = onKeyboardAction,
                shape = MaterialTheme.shapes.medium,
                textStyle = MaterialTheme.typography.bodyMedium,
                colors = colors,
            )
        } else {
            OutlinedSecureTextField(
                state = state,
                modifier = modifier,
                enabled = enabled,
                inputTransformation = editObserver,
                textObfuscationMode =
                    if (passwordVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
                placeholder = placeholderText,
                contentPadding = fieldPadding,
                leadingIcon = leading,
                trailingIcon = trailingIcon,
                isError = error != null,
                supportingText = supporting,
                keyboardOptions = keyboardOptions,
                onKeyboardAction = onKeyboardAction,
                shape = MaterialTheme.shapes.medium,
                textStyle = MaterialTheme.typography.bodyMedium,
                colors = colors,
            )
        }
    }
}
