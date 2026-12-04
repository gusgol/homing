package com.gusgol.homing

import android.app.Application

class HomingApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // The Google Services plugin has already created the default Firebase app at this point.
        initializeBackend(firebaseEmulatorHost = BuildConfig.FIREBASE_EMULATOR_HOST)
    }
}
