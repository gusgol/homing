package com.gusgol.homing.core.domain.auth

/** Client-side form checks. The provider still validates; these only give faster, clearer feedback. */
enum class FieldError {
    Required,
    InvalidEmail,
    PasswordTooShort,
    PasswordsDoNotMatch,
    TooLong,
}

object CredentialValidation {
    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_DISPLAY_NAME_LENGTH = 100
    const val MAX_EMAIL_LENGTH = 254

    private val emailShape = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun email(value: String): FieldError? {
        val email = value.trim()
        return when {
            email.isEmpty() -> FieldError.Required
            email.length > MAX_EMAIL_LENGTH -> FieldError.TooLong
            !emailShape.matches(email) -> FieldError.InvalidEmail
            else -> null
        }
    }

    /** For signing in: any non-empty password, so existing accounts with older rules still work. */
    fun existingPassword(value: String): FieldError? = if (value.isEmpty()) FieldError.Required else null

    fun newPassword(value: String): FieldError? =
        when {
            value.isEmpty() -> FieldError.Required
            value.length < MIN_PASSWORD_LENGTH -> FieldError.PasswordTooShort
            else -> null
        }

    fun passwordConfirmation(
        password: String,
        confirmation: String,
    ): FieldError? =
        when {
            confirmation.isEmpty() -> FieldError.Required
            confirmation != password -> FieldError.PasswordsDoNotMatch
            else -> null
        }

    fun displayName(value: String): FieldError? {
        val name = value.trim()
        return when {
            name.isEmpty() -> FieldError.Required
            name.length > MAX_DISPLAY_NAME_LENGTH -> FieldError.TooLong
            else -> null
        }
    }
}
