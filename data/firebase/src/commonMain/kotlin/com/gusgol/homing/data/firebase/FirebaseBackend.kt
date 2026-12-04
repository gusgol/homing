package com.gusgol.homing.data.firebase

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.storage.FirebaseStorage
import dev.gitlive.firebase.storage.storage

/** Emulator Suite ports. Keep in sync with `firebase.json`. */
object FirebaseEmulatorPorts {
    const val AUTH = 9099
    const val FIRESTORE = 8080
    const val STORAGE = 9199
}

/**
 * Firebase wiring for the shared code. The default Firebase app itself is created by each platform
 * before this runs: on Android by the Google Services plugin, on iOS by `FirebaseApp.configure()`.
 */
object FirebaseBackend {
    private var emulatorHost: String? = null

    /**
     * Routes Auth, Firestore, and Storage to the local Emulator Suite at [host].
     * Must run before any other Firebase call; repeated calls are ignored.
     */
    fun useEmulators(host: String) {
        if (emulatorHost != null) return
        Firebase.auth.useEmulator(host, FirebaseEmulatorPorts.AUTH)
        Firebase.firestore.useEmulator(host, FirebaseEmulatorPorts.FIRESTORE)
        Firebase.storage.useEmulator(host, FirebaseEmulatorPorts.STORAGE)
        emulatorHost = host
    }

    internal val storage: FirebaseStorage get() = Firebase.storage

    /** The Firestore instance to use now. Never cache it: [clearLocalData] replaces it. */
    internal val firestore: FirebaseFirestore get() = Firebase.firestore

    /**
     * Deletes the Firestore cache on this device, so the next account to sign in cannot read the previous
     * account's Searches from disk (the server rules would refuse them, but the cache answers first).
     * The current instance is shut down; the next [firestore] call gets a fresh one.
     */
    internal suspend fun clearLocalData() {
        val current = Firebase.firestore
        current.terminate()
        current.clearPersistence()
        emulatorHost?.let { Firebase.firestore.useEmulator(it, FirebaseEmulatorPorts.FIRESTORE) }
    }
}
