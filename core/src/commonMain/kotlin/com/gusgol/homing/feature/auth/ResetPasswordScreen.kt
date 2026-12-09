package com.gusgol.homing.feature.auth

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
import com.gusgol.homing.resources.reset_body
import com.gusgol.homing.resources.reset_remembered
import com.gusgol.homing.resources.reset_sent
import com.gusgol.homing.resources.reset_submit
import com.gusgol.homing.resources.reset_title
import com.gusgol.homing.resources.sign_up_sign_in
import com.gusgol.homing.ui.components.FormScaffold
import com.gusgol.homing.ui.components.HomingTextField
import com.gusgol.homing.ui.components.MessageBanner
import org.jetbrains.compose.resources.stringResource

/** Stitch A4. */
@Composable
fun ResetPasswordScreen(
    viewModel: ResetPasswordViewModel,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FormScaffold(
        title = stringResource(Res.string.reset_title),
        body = stringResource(Res.string.reset_body),
        onBack = onBack,
        footer = {
            AuthFooterLink(
                prompt = stringResource(Res.string.reset_remembered),
                action = stringResource(Res.string.sign_up_sign_in),
                onClick = onSignIn,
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
            contentType = ContentType.EmailAddress,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Send,
            onImeAction = viewModel::submit,
            enabled = !state.submitting,
        )
        MessageBanner(message = state.error.text(), isError = true)
        MessageBanner(message = if (state.sent) stringResource(Res.string.reset_sent) else null, isError = false)
        PrimaryActionButton(
            text = stringResource(Res.string.reset_submit),
            onClick = viewModel::submit,
            loading = state.submitting,
        )
    }
}
