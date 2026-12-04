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
                MembersDestination("s1"),
                InviteMemberDestination("s1"),
                JoinSearchDestination("s1", "0".repeat(64)),
                OpenInviteDestination,
                CaptureDestination(),
                CaptureDestination(sharedImage = true),
                CaptureDestination("s1", "Olha https://example.test/a"),
                ListingReviewDestination("s1", "l1"),
            )

        destinations.forEach { key ->
            assertNotNull(
                navKeySerializers.getPolymorphic(NavKey::class, key),
                "${key::class.simpleName} is missing from navKeySerializers",
            )
        }
    }
}
