package com.gusgol.homing.ui.components

import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.field_error_invalid_email
import com.gusgol.homing.resources.field_error_invalid_invite_link
import com.gusgol.homing.resources.field_error_invalid_number
import com.gusgol.homing.resources.field_error_invalid_url
import com.gusgol.homing.resources.field_error_own_email
import com.gusgol.homing.resources.field_error_password_too_short
import com.gusgol.homing.resources.field_error_passwords_do_not_match
import com.gusgol.homing.resources.field_error_required
import com.gusgol.homing.resources.field_error_too_long
import com.gusgol.homing.resources.field_error_unsupported_url
import org.jetbrains.compose.resources.StringResource

internal fun FieldError.stringRes(): StringResource =
    when (this) {
        FieldError.Required -> Res.string.field_error_required
        FieldError.InvalidEmail -> Res.string.field_error_invalid_email
        FieldError.PasswordTooShort -> Res.string.field_error_password_too_short
        FieldError.PasswordsDoNotMatch -> Res.string.field_error_passwords_do_not_match
        FieldError.TooLong -> Res.string.field_error_too_long
        FieldError.OwnEmail -> Res.string.field_error_own_email
        FieldError.InvalidInviteLink -> Res.string.field_error_invalid_invite_link
        FieldError.InvalidUrl -> Res.string.field_error_invalid_url
        FieldError.UnsupportedUrl -> Res.string.field_error_unsupported_url
        FieldError.InvalidNumber -> Res.string.field_error_invalid_number
    }
