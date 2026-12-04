package com.gusgol.homing.data.firebase

import com.gusgol.homing.core.domain.auth.AuthError
import com.gusgol.homing.core.domain.auth.AuthUser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AuthErrorMappingTest {
    @Test
    fun mapsAndroidAndIosCodesToTheSameDomainError() {
        val pairs =
            mapOf(
                AuthError.InvalidEmail to listOf("ERROR_INVALID_EMAIL", "17008"),
                AuthError.UserDisabled to listOf("ERROR_USER_DISABLED", "17005"),
                AuthError.InvalidCredentials to
                    listOf(
                        "ERROR_WRONG_PASSWORD",
                        "17009",
                        "ERROR_USER_NOT_FOUND",
                        "17011",
                    ),
                AuthError.EmailAlreadyInUse to listOf("ERROR_EMAIL_ALREADY_IN_USE", "17007"),
                AuthError.WeakPassword to listOf("ERROR_WEAK_PASSWORD", "17026"),
                AuthError.TooManyRequests to listOf("ERROR_TOO_MANY_REQUESTS", "17010"),
                AuthError.Network to listOf("ERROR_NETWORK_REQUEST_FAILED", "17020"),
            )
        pairs.forEach { (expected, codes) -> codes.forEach { assertEquals(expected, authErrorForCode(it), it) } }
        assertNull(authErrorForCode(null))
        assertNull(authErrorForCode("SOMETHING_NEW"))
    }

    @Test
    fun unknownExceptionsMapToUnknown() {
        assertEquals(AuthError.Unknown, IllegalStateException("boom").toAuthError())
    }

    @Test
    fun profileMergeKeepsStoredValuesWhenTheProviderHasNone() {
        val stored = FirestoreUserProfileRepository.ProfileFields("Ana", "ana@old.test", "https://img.test/a.png")
        val merged = stored.mergedWith(AuthUser("u1", email = "ana@new.test", displayName = null, avatarUrl = null))
        assertEquals("Ana", merged.displayName)
        assertEquals("ana@new.test", merged.email)
        assertEquals("https://img.test/a.png", merged.avatarUrl)
    }
}
