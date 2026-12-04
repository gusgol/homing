package com.gusgol.homing.core.domain.auth

import com.gusgol.homing.core.domain.FieldError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CredentialValidationTest {
    @Test
    fun email() {
        assertEquals(FieldError.Required, CredentialValidation.email("  "))
        assertEquals(FieldError.InvalidEmail, CredentialValidation.email("gustavo"))
        assertEquals(FieldError.InvalidEmail, CredentialValidation.email("a@b"))
        assertEquals(FieldError.TooLong, CredentialValidation.email("a".repeat(250) + "@b.co"))
        assertNull(CredentialValidation.email(" ana@exemplo.com.br "))
    }

    @Test
    fun passwords() {
        assertEquals(FieldError.Required, CredentialValidation.existingPassword(""))
        assertNull(CredentialValidation.existingPassword("123"))
        assertEquals(FieldError.PasswordTooShort, CredentialValidation.newPassword("1234567"))
        assertNull(CredentialValidation.newPassword("12345678"))
        assertEquals(FieldError.PasswordsDoNotMatch, CredentialValidation.passwordConfirmation("12345678", "12345679"))
        assertEquals(FieldError.Required, CredentialValidation.passwordConfirmation("12345678", ""))
        assertNull(CredentialValidation.passwordConfirmation("12345678", "12345678"))
    }

    @Test
    fun displayName() {
        assertEquals(FieldError.Required, CredentialValidation.displayName(" "))
        assertEquals(FieldError.TooLong, CredentialValidation.displayName("a".repeat(101)))
        assertNull(CredentialValidation.displayName("Ana Souza"))
    }
}
