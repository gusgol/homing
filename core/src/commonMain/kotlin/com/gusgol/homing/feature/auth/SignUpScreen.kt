package com.gusgol.homing.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.component.PrimaryActionButton
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.auth_email_label
import com.gusgol.homing.resources.auth_email_placeholder
import com.gusgol.homing.resources.auth_password_label
import com.gusgol.homing.resources.sign_up_body
import com.gusgol.homing.resources.sign_up_confirm_label
import com.gusgol.homing.resources.sign_up_confirm_placeholder
import com.gusgol.homing.resources.sign_up_consent
import com.gusgol.homing.resources.sign_up_consent_required
import com.gusgol.homing.resources.sign_up_have_account
import com.gusgol.homing.resources.sign_up_name_label
import com.gusgol.homing.resources.sign_up_name_placeholder
import com.gusgol.homing.resources.sign_up_password_placeholder
import com.gusgol.homing.resources.sign_up_sign_in
import com.gusgol.homing.resources.sign_up_submit
import com.gusgol.homing.resources.sign_up_title
import com.gusgol.homing.ui.components.FormScaffold
import com.gusgol.homing.ui.components.HomingTextField
import com.gusgol.homing.ui.components.MessageBanner
import com.gusgol.homing.ui.components.PasswordToggle
import org.jetbrains.compose.resources.stringResource

@Composable
fun SignUpScreen(
    viewModel: SignUpViewModel,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val enabled = !state.submitting
    FormScaffold(
        title = stringResource(Res.string.sign_up_title),
        body = stringResource(Res.string.sign_up_body),
        onBack = onBack,
        footer = {
            AuthFooterLink(
                prompt = stringResource(Res.string.sign_up_have_account),
                action = stringResource(Res.string.sign_up_sign_in),
                onClick = onSignIn,
            )
        },
        modifier = modifier,
    ) {
        HomingTextField(
            state = viewModel.name,
            onEdited = viewModel::onNameEdited,
            label = stringResource(Res.string.sign_up_name_label),
            placeholder = stringResource(Res.string.sign_up_name_placeholder),
            error = state.nameError,
            contentType = ContentType.PersonFullName,
            keyboardType = KeyboardType.Text,
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Next,
            enabled = enabled,
        )
        HomingTextField(
            state = viewModel.email,
            onEdited = viewModel::onEmailEdited,
            label = stringResource(Res.string.auth_email_label),
            placeholder = stringResource(Res.string.auth_email_placeholder),
            leadingIcon = HomingIcons.Mail,
            error = state.emailError,
            contentType = ContentType.EmailAddress + ContentType.NewUsername,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
            enabled = enabled,
        )
        val toggle = PasswordToggle(state.passwordVisible, viewModel::onTogglePasswordVisibility)
        HomingTextField(
            state = viewModel.password,
            onEdited = viewModel::onPasswordEdited,
            label = stringResource(Res.string.auth_password_label),
            placeholder = stringResource(Res.string.sign_up_password_placeholder),
            leadingIcon = HomingIcons.Lock,
            error = state.passwordError,
            contentType = ContentType.NewPassword,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Next,
            enabled = enabled,
            password = toggle,
        )
        HomingTextField(
            state = viewModel.confirmation,
            onEdited = viewModel::onConfirmationEdited,
            label = stringResource(Res.string.sign_up_confirm_label),
            placeholder = stringResource(Res.string.sign_up_confirm_placeholder),
            leadingIcon = HomingIcons.Lock,
            error = state.confirmationError,
            contentType = ContentType.NewPassword,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            onImeAction = viewModel::submit,
            enabled = enabled,
            password = PasswordToggle(state.confirmationVisible, viewModel::onToggleConfirmationVisibility),
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = state.consentAccepted,
                        enabled = enabled,
                        role = Role.Checkbox,
                        onValueChange = viewModel::onConsentChanged,
                    ).minimumInteractiveComponentSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HomingTheme.spacing.gutterSm),
        ) {
            Checkbox(checked = state.consentAccepted, onCheckedChange = null, enabled = enabled)
            Text(stringResource(Res.string.sign_up_consent), style = MaterialTheme.typography.bodyMedium)
        }
        MessageBanner(
            message = if (state.showConsentError) stringResource(Res.string.sign_up_consent_required) else null,
            isError = true,
        )
        MessageBanner(message = state.error.text(), isError = true)
        PrimaryActionButton(
            text = stringResource(Res.string.sign_up_submit),
            onClick = viewModel::submit,
            loading = state.submitting,
        )
    }
}
