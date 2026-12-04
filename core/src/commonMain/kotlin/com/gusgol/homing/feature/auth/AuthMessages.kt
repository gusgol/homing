package com.gusgol.homing.feature.auth

import com.gusgol.homing.core.domain.auth.AuthError
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.auth_error_email_in_use
import com.gusgol.homing.resources.auth_error_invalid_credentials
import com.gusgol.homing.resources.auth_error_invalid_email
import com.gusgol.homing.resources.auth_error_network
import com.gusgol.homing.resources.auth_error_too_many_requests
import com.gusgol.homing.resources.auth_error_unknown
import com.gusgol.homing.resources.auth_error_user_disabled
import com.gusgol.homing.resources.auth_error_weak_password
import org.jetbrains.compose.resources.StringResource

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
