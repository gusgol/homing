package com.gusgol.homing.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertNotNull

class NavKeySerializersTest {
    @Test
    fun everyDestinationIsRegisteredForBackStackSaving() {
        val destinations: List<NavKey> =
            listOf(
                WelcomeDestination,
                SignInDestination,
                SignUpDestination,
                ResetPasswordDestination("ana@example.test"),
                SearchesDestination,
                ProfileDestination,
                SearchDestination("s1"),
                SearchEditorDestination(),
                SearchEditorDestination("s1"),
            )

        destinations.forEach { key ->
            assertNotNull(
                navKeySerializers.getPolymorphic(NavKey::class, key),
                "${key::class.simpleName} is missing from navKeySerializers",
            )
        }
    }
}
