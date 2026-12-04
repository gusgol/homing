import FirebaseCore
import Shared
import SwiftUI

@main
struct iOSApp: App {
    init() {
        // Reads the GoogleService-Info.plist copied in for this build's environment (HOMING_FIREBASE_ENV).
        FirebaseApp.configure()
        // Set HOMING_FIREBASE_EMULATOR_HOST (e.g. 127.0.0.1) to use the local Emulator Suite; empty = real project.
        let emulatorHost = Bundle.main.object(forInfoDictionaryKey: "HomingFirebaseEmulatorHost") as? String
        AppBackendKt.initializeBackend(firebaseEmulatorHost: emulatorHost)
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                // Invite links (homing://invite?...); the shared code ignores anything else.
                .onOpenURL { url in _ = AppBackendKt.openUrl(url: url.absoluteString) }
        }
    }
}
