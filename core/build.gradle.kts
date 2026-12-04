import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Firebase-free shared code: domain, navigation, features. Theme lives in :core:designsystem.
// Must not depend on :data:* modules (AGENTS.md §4). Its tests run on the JVM and the iOS simulator.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    android {
        namespace = "com.gusgol.homing.core"
        compileSdk {
            version =
                release(
                    libs.versions.android.compileSdk
                        .get()
                        .toInt(),
                ) {
                    minorApiLevel =
                        libs.versions.android.compileSdkMinor
                            .get()
                            .toInt()
                }
        }
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        androidResources { enable = true }
        // Runs commonTest on the JVM: the fast path for CI and local checks.
        withHostTest {}
    }

    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            implementation(projects.core.designsystem)
            implementation(libs.compose.material3)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.ui.tooling.preview)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.androidx.lifecycle.viewmodel.navigation3)
            implementation(libs.androidx.navigation3.ui)
            api(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.serialization.core)
            // Listing photos from their portals (issue #8); the engine is per platform.
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
        }
        androidMain.dependencies {
            // Photo Picker launcher (rememberLauncherForActivityResult).
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.okhttp)
            // Search map (issue #10): Google Maps on Android; iOS uses MapKit from the platform.
            implementation(libs.maps.compose)
            implementation(libs.play.services.maps)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        // Compose UI tests run on the iOS simulator (runComposeUiTest needs no Android device there).
        iosTest.dependencies {
            implementation(libs.compose.ui.test)
        }
    }
}

compose.resources {
    packageOfResClass = "com.gusgol.homing.resources"
    publicResClass = false
}
