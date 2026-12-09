package com.gusgol.homing.feature.auth

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.component.PrimaryActionButton
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.auth_email_label
import com.gusgol.homing.resources.auth_email_placeholder
import com.gusgol.homing.resources.auth_password_label
import com.gusgol.homing.resources.sign_in_body
import com.gusgol.homing.resources.sign_in_create_account
import com.gusgol.homing.resources.sign_in_forgot_password
import com.gusgol.homing.resources.sign_in_no_account
import com.gusgol.homing.resources.sign_in_submit
import com.gusgol.homing.resources.sign_in_title
import com.gusgol.homing.ui.components.FormScaffold
import com.gusgol.homing.ui.components.HomingTextField
import com.gusgol.homing.ui.components.MessageBanner
import com.gusgol.homing.ui.components.PasswordToggle
import org.jetbrains.compose.resources.stringResource

/** Stitch A2. Google sign-in is not offered yet (no working end-to-end flow; see issue #3 PR notes). */
@Composable
fun SignInScreen(
    viewModel: SignInViewModel,
    onBack: () -> Unit,
    onForgotPassword: (email: String) -> Unit,
    onCreateAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FormScaffold(
        title = stringResource(Res.string.sign_in_title),
        body = stringResource(Res.string.sign_in_body),
        onBack = onBack,
        footer = {
            AuthFooterLink(
                prompt = stringResource(Res.string.sign_in_no_account),
                action = stringResource(Res.string.sign_in_create_account),
                onClick = onCreateAccount,
            )
        },
        modifier = modifier,
    ) {
        HomingTextField(
            state = viewModel.email,
            onEdited = viewModel::onEmailEdited,
            label = stringResource(Res.string.auth_email_label),
            placeholder = stringResource(Res.string.auth_email_placeholder),
            leadingIcon = HomingIcons.Mail,
            error = state.emailError,
            contentType = ContentType.EmailAddress + ContentType.Username,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
            enabled = !state.submitting,
        )
        HomingTextField(
            state = viewModel.password,
            onEdited = viewModel::onPasswordEdited,
            label = stringResource(Res.string.auth_password_label),
            placeholder = "",
            leadingIcon = HomingIcons.Lock,
            error = state.passwordError,
            contentType = ContentType.Password,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            onImeAction = viewModel::submit,
            enabled = !state.submitting,
            password = PasswordToggle(state.passwordVisible, viewModel::onTogglePasswordVisibility),
            labelAction = {
                TextButton(onClick = { onForgotPassword(viewModel.email.text.toString()) }) {
                    Text(
                        stringResource(Res.string.sign_in_forgot_password),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            },
        )
        MessageBanner(message = state.error.text(), isError = true)
        PrimaryActionButton(
            text = stringResource(Res.string.sign_in_submit),
            onClick = viewModel::submit,
            loading = state.submitting,
        )
    }
}
