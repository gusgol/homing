package com.gusgol.homing.feature.auth

import com.gusgol.homing.core.domain.auth.AuthError
import com.gusgol.homing.core.domain.auth.FieldError
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.auth_error_email_in_use
import com.gusgol.homing.resources.auth_error_invalid_credentials
import com.gusgol.homing.resources.auth_error_invalid_email
import com.gusgol.homing.resources.auth_error_network
import com.gusgol.homing.resources.auth_error_too_many_requests
import com.gusgol.homing.resources.auth_error_unknown
import com.gusgol.homing.resources.auth_error_user_disabled
import com.gusgol.homing.resources.auth_error_weak_password
import com.gusgol.homing.resources.field_error_invalid_email
import com.gusgol.homing.resources.field_error_password_too_short
import com.gusgol.homing.resources.field_error_passwords_do_not_match
import com.gusgol.homing.resources.field_error_required
import com.gusgol.homing.resources.field_error_too_long
import org.jetbrains.compose.resources.StringResource

internal fun FieldError.message(): StringResource =
    when (this) {
        FieldError.Required -> Res.string.field_error_required
        FieldError.InvalidEmail -> Res.string.field_error_invalid_email
        FieldError.PasswordTooShort -> Res.string.field_error_password_too_short
        FieldError.PasswordsDoNotMatch -> Res.string.field_error_passwords_do_not_match
        FieldError.TooLong -> Res.string.field_error_too_long
    }

internal fun AuthError.message(): StringResource =
    when (this) {
        AuthError.InvalidCredentials -> Res.string.auth_error_invalid_credentials
        AuthError.EmailAlreadyInUse -> Res.string.auth_error_email_in_use
        AuthError.WeakPassword -> Res.string.auth_error_weak_password
        AuthError.InvalidEmail -> Res.string.auth_error_invalid_email
        AuthError.UserDisabled -> Res.string.auth_error_user_disabled
        AuthError.TooManyRequests -> Res.string.auth_error_too_many_requests
        AuthError.Network -> Res.string.auth_error_network
        AuthError.Unknown -> Res.string.auth_error_unknown
    }
