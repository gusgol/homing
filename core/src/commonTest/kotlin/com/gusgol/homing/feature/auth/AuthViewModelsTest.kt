package com.gusgol.homing.feature.auth

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.auth.AuthError
import com.gusgol.homing.core.domain.auth.AuthResult
import com.gusgol.homing.core.domain.auth.AuthSession
import com.gusgol.homing.core.domain.auth.FakeAuthRepository
import com.gusgol.homing.core.domain.auth.FakeUserProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelsTest {
    private lateinit var dispatcher: TestDispatcher
    private lateinit var sessionScope: CoroutineScope
    private val auth = FakeAuthRepository()
    private lateinit var session: AuthSession

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        sessionScope = CoroutineScope(dispatcher)
        session = AuthSession(auth, FakeUserProfileRepository(), sessionScope)
    }

    @AfterTest
    fun tearDown() {
        sessionScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun signInValidatesBeforeCallingTheProvider() =
        runTest(dispatcher) {
            val vm = SignInViewModel(session)
            vm.email.setTextAndPlaceCursorAtEnd("not-an-email")

            vm.submit()
            testScheduler.advanceUntilIdle()

            assertEquals(FieldError.InvalidEmail, vm.state.value.emailError)
            assertEquals(FieldError.Required, vm.state.value.passwordError)
            assertTrue(auth.calls.isEmpty())

            vm.onEmailEdited()
            assertNull(vm.state.value.emailError, "editing clears the field error")
        }

    @Test
    fun signInFailureIsShownAndRecoverable() =
        runTest(dispatcher) {
            auth.nextResult = AuthResult.Failure(AuthError.InvalidCredentials)
            val vm = SignInViewModel(session)
            vm.email.setTextAndPlaceCursorAtEnd(" ana@example.test ")
            vm.password.setTextAndPlaceCursorAtEnd("wrong-password")

            vm.submit()
            assertTrue(vm.state.value.submitting)
            testScheduler.advanceUntilIdle()

            assertFalse(vm.state.value.submitting)
            assertEquals(AuthError.InvalidCredentials, vm.state.value.error)
            assertEquals(listOf("signIn:ana@example.test"), auth.calls)

            vm.onPasswordEdited()
            assertNull(vm.state.value.error)
        }

    @Test
    fun signUpChecksEveryFieldAndSubmitsOnce() =
        runTest(dispatcher) {
            val vm = SignUpViewModel(session)
            vm.password.setTextAndPlaceCursorAtEnd("short")
            vm.confirmation.setTextAndPlaceCursorAtEnd("other")

            vm.submit()
            testScheduler.advanceUntilIdle()
            with(vm.state.value) {
                assertEquals(FieldError.Required, nameError)
                assertEquals(FieldError.Required, emailError)
                assertEquals(FieldError.PasswordTooShort, passwordError)
                assertEquals(FieldError.PasswordsDoNotMatch, confirmationError)
            }

            vm.name.setTextAndPlaceCursorAtEnd("Ana")
            vm.email.setTextAndPlaceCursorAtEnd("ana@example.test")
            vm.password.setTextAndPlaceCursorAtEnd("long-enough")
            vm.confirmation.setTextAndPlaceCursorAtEnd("long-enough")
            assertFalse(vm.state.value.consentAccepted)
            vm.submit()
            testScheduler.advanceUntilIdle()
            assertTrue(vm.state.value.showConsentError)
            assertTrue(auth.calls.isEmpty())

            vm.onConsentChanged(true)
            assertFalse(vm.state.value.showConsentError)
            vm.onConsentChanged(false)
            vm.submit()
            testScheduler.advanceUntilIdle()
            assertTrue(auth.calls.isEmpty())

            vm.onConsentChanged(true)
            vm.submit()
            vm.submit() // ignored while submitting
            testScheduler.advanceUntilIdle()

            assertEquals(listOf("signUp:Ana:ana@example.test"), auth.calls)
        }

    @Test
    fun signUpPasswordVisibilityIsIndependent() {
        val vm = SignUpViewModel(session)
        vm.onToggleConfirmationVisibility()
        assertTrue(vm.state.value.confirmationVisible)
        assertFalse(vm.state.value.passwordVisible)
        vm.onTogglePasswordVisibility()
        vm.onToggleConfirmationVisibility()
        assertTrue(vm.state.value.passwordVisible)
        assertFalse(vm.state.value.confirmationVisible)
    }

    @Test
    fun resetPasswordReportsSentOrError() =
        runTest(dispatcher) {
            val vm = ResetPasswordViewModel(session, initialEmail = "ana@example.test")
            vm.submit()
            testScheduler.advanceUntilIdle()
            assertTrue(vm.state.value.sent)

            auth.resetError = AuthError.Network
            vm.submit()
            testScheduler.advanceUntilIdle()
            assertFalse(vm.state.value.sent)
            assertEquals(AuthError.Network, vm.state.value.error)
        }
}
