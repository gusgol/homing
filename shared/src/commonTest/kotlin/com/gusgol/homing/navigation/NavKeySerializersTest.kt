package com.gusgol.homing.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertNotNull

class NavKeySerializersTest {
    @Test
    fun everyDestinationIsRegisteredForBackStackSaving() {
        val destinations: List<NavKey> = listOf(HomeDestination)

        destinations.forEach { key ->
            assertNotNull(
                navKeySerializers.getPolymorphic(NavKey::class, key),
                "${key::class.simpleName} is missing from navKeySerializers",
            )
        }
    }
}
