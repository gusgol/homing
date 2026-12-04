package com.gusgol.homing.core.domain

/** Why a form field was rejected. Shared by every form so the UI maps each case to one message. */
enum class FieldError {
    Required,
    InvalidEmail,
    PasswordTooShort,
    PasswordsDoNotMatch,
    TooLong,

    /** Inviting your own email address. */
    OwnEmail,

    /** Text that holds no valid Homing invite link. */
    InvalidInviteLink,

    /** Text that holds no http(s) link. */
    InvalidUrl,

    /** A link Homing won't read: private address, odd port, or credentials in it. */
    UnsupportedUrl,

    /** Not a number in the expected format. */
    InvalidNumber,
}
