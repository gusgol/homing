package com.gusgol.homing.core.domain

/** Why a form field was rejected. Shared by every form so the UI maps each case to one message. */
enum class FieldError {
    Required,
    InvalidEmail,
    PasswordTooShort,
    PasswordsDoNotMatch,
    TooLong,
}
