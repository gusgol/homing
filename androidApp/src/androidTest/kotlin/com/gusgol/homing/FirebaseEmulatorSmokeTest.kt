package com.gusgol.homing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gusgol.homing.core.domain.backend.BackendHealth
import com.gusgol.homing.data.firebase.FirebaseBackend
import com.gusgol.homing.data.firebase.firebaseBackendHealthCheck
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/**
 * Requires the Firebase Emulator Suite on the host. Run with:
 * firebase emulators:exec "./gradlew :androidApp:connectedDevDebugAndroidTest"
 */
@RunWith(AndroidJUnit4::class)
class FirebaseEmulatorSmokeTest {
    @Test
    fun authenticatesAndRoundTripsAFixtureThroughTheEmulators() =
        runTest(timeout = 60.seconds) {
            FirebaseBackend.useEmulators(host = "10.0.2.2")

            val health = firebaseBackendHealthCheck().check()

            assertEquals(BackendHealth.Healthy, health)
        }
}
