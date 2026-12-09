package com.gusgol.homing.feature.auth

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.auth.AuthError
import com.gusgol.homing.core.domain.auth.AuthResult
import com.gusgol.homing.core.domain.auth.AuthSession
import com.gusgol.homing.core.domain.auth.CredentialValidation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Field text lives in TextFieldState (owned here so it survives configuration changes); everything else is
// immutable UI state. Successful sign-in/sign-up needs no navigation here: AuthSession reports the new user and the app
// swaps the signed-out graph for the signed-in one, so these screens leave on their own.

data class SignInUiState(
    val passwordVisible: Boolean = false,
    val emailError: FieldError? = null,
    val passwordError: FieldError? = null,
    val submitting: Boolean = false,
    val error: AuthError? = null,
)

class SignInViewModel(
    private val session: AuthSession,
) : ViewModel() {
    val email = TextFieldState()
    val password = TextFieldState()
    private val mutableState = MutableStateFlow(SignInUiState())
    val state: StateFlow<SignInUiState> = mutableState.asStateFlow()

    fun onEmailEdited() = mutableState.update { it.copy(emailError = null, error = null) }

    fun onPasswordEdited() = mutableState.update { it.copy(passwordError = null, error = null) }

    fun onTogglePasswordVisibility() = mutableState.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun submit() {
        val current = mutableState.value
        if (current.submitting) return
        val email = email.text.toString()
        val password = password.text.toString()
        val emailError = CredentialValidation.email(email)
        val passwordError = CredentialValidation.existingPassword(password)
        if (emailError != null || passwordError != null) {
            mutableState.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        mutableState.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            val result = session.signIn(email, password)
            if (result is AuthResult.Failure) mutableState.update { it.copy(submitting = false, error = result.error) }
        }
    }
}

data class SignUpUiState(
    val confirmationVisible: Boolean = false,
    val consentAccepted: Boolean = false,
    val showConsentError: Boolean = false,
    val passwordVisible: Boolean = false,
    val nameError: FieldError? = null,
    val emailError: FieldError? = null,
    val passwordError: FieldError? = null,
    val confirmationError: FieldError? = null,
    val submitting: Boolean = false,
    val error: AuthError? = null,
)

class SignUpViewModel(
    private val session: AuthSession,
) : ViewModel() {
    val name = TextFieldState()
    val email = TextFieldState()
    val password = TextFieldState()
    val confirmation = TextFieldState()
    private val mutableState = MutableStateFlow(SignUpUiState())
    val state: StateFlow<SignUpUiState> = mutableState.asStateFlow()

    fun onToggleConfirmationVisibility() =
        mutableState.update { it.copy(confirmationVisible = !it.confirmationVisible) }

    fun onConsentChanged(accepted: Boolean) =
        mutableState.update { it.copy(consentAccepted = accepted, showConsentError = false) }

    fun onNameEdited() = mutableState.update { it.copy(nameError = null, error = null) }

    fun onEmailEdited() = mutableState.update { it.copy(emailError = null, error = null) }

    fun onPasswordEdited() = mutableState.update { it.copy(passwordError = null, error = null) }

    fun onConfirmationEdited() = mutableState.update { it.copy(confirmationError = null, error = null) }

    fun onTogglePasswordVisibility() = mutableState.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun submit() {
        val current = mutableState.value
        if (current.submitting) return
        val name = name.text.toString()
        val email = email.text.toString()
        val password = password.text.toString()
        val validated =
            current.copy(
                showConsentError = !current.consentAccepted,
                nameError = CredentialValidation.displayName(name),
                emailError = CredentialValidation.email(email),
                passwordError = CredentialValidation.newPassword(password),
                confirmationError = CredentialValidation.passwordConfirmation(password, confirmation.text.toString()),
            )
        if (validated.showConsentError ||
            listOfNotNull(
                validated.nameError,
                validated.emailError,
                validated.passwordError,
                validated.confirmationError,
            ).isNotEmpty()
        ) {
            mutableState.value = validated
            return
        }
        mutableState.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            val result = session.signUp(name, email, password)
            if (result is AuthResult.Failure) mutableState.update { it.copy(submitting = false, error = result.error) }
        }
    }
}

data class ResetPasswordUiState(
    val emailError: FieldError? = null,
    val submitting: Boolean = false,
    val sent: Boolean = false,
    val error: AuthError? = null,
)

class ResetPasswordViewModel(
    private val session: AuthSession,
    initialEmail: String = "",
) : ViewModel() {
    val email = TextFieldState(initialEmail)
    private val mutableState = MutableStateFlow(ResetPasswordUiState())
    val state: StateFlow<ResetPasswordUiState> = mutableState.asStateFlow()

    fun onEmailEdited() = mutableState.update { it.copy(emailError = null, error = null, sent = false) }

    fun submit() {
        val current = mutableState.value
        if (current.submitting) return
        val email = email.text.toString()
        val emailError = CredentialValidation.email(email)
        if (emailError != null) {
            mutableState.update { it.copy(emailError = emailError) }
            return
        }
        mutableState.update { it.copy(submitting = true, error = null, sent = false) }
        viewModelScope.launch {
            val error = session.sendPasswordReset(email)
            mutableState.update { it.copy(submitting = false, error = error, sent = error == null) }
        }
    }
}
