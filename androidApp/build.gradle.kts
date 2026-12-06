import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.google.services)
}

// Point debug builds at the local Firebase Emulator Suite: ./gradlew ... -Phoming.firebase.emulator=true
val useFirebaseEmulator = providers.gradleProperty("homing.firebase.emulator").orNull == "true"

// Google Maps key (issue #10): MAPS_API_KEY in local.properties (gitignored), a Gradle property, or the
// environment. Never committed. Without it the app builds and its map view says the map is unavailable.
val mapsApiKey: String =
    providers.gradleProperty("MAPS_API_KEY").orNull
        ?: providers.environmentVariable("MAPS_API_KEY").orNull
        ?: rootProject.file("local.properties").takeIf { it.exists() }?.let { file ->
            Properties().apply { file.inputStream().use { load(it) } }.getProperty("MAPS_API_KEY")
        }
        ?: ""

val distributionKeystore = providers.environmentVariable("HOMING_ANDROID_KEYSTORE_PATH")

android {
    namespace = "com.gusgol.homing"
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

    defaultConfig {
        applicationId = "com.gusgol.homing"
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
        versionCode = providers.gradleProperty("homing.android.versionCode").map(String::toInt).getOrElse(1)
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // 10.0.2.2 is the host machine as seen from the Android emulator.
        buildConfigField("String", "FIREBASE_EMULATOR_HOST", if (useFirebaseEmulator) "\"10.0.2.2\"" else "null")
        manifestPlaceholders["mapsApiKey"] = mapsApiKey
    }

    val devDistributionSigning =
        distributionKeystore.orNull?.let { path ->
            signingConfigs.create("devDistribution") {
                storeFile = file(path)
                storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").get()
            }
        }

    // One Firebase project per environment. Each flavor needs src/<flavor>/google-services.json (gitignored).
    flavorDimensions += "env"
    productFlavors {
        create("dev") {
            dimension = "env"
            applicationIdSuffix = ".dev"
            if (devDistributionSigning != null) signingConfig = devDistributionSigning
        }
        create("prod") {
            // No prod Firebase project yet (tracked with the release work in #14).
            dimension = "env"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Prod has no Firebase project yet (#14). Its variants exist only once src/prod/google-services.json does,
// so `./gradlew check` and `assemble` keep working until then.
val hasProdFirebaseConfig = file("src/prod/google-services.json").exists()
androidComponents {
    beforeVariants(selector().withFlavor("env" to "prod")) { variant ->
        variant.enable = hasProdFirebaseConfig
    }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
    debugImplementation(libs.compose.ui.tooling)

    androidTestImplementation(libs.kotlin.test)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
