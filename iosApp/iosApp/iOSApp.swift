import FirebaseAppCheck
import FirebaseCore
import Shared
import SwiftUI

@main
struct iOSApp: App {
    @Environment(\.scenePhase) private var scenePhase

    init() {
        // Set HOMING_FIREBASE_EMULATOR_HOST (e.g. 127.0.0.1) to use the local Emulator Suite; empty = real project.
        let emulatorHost = Bundle.main.object(forInfoDictionaryKey: "HomingFirebaseEmulatorHost") as? String
        if emulatorHost?.isEmpty != false {
            #if DEBUG && targetEnvironment(simulator)
                AppCheck.setAppCheckProviderFactory(AppCheckDebugProviderFactory())
            #else
                AppCheck.setAppCheckProviderFactory(DeviceCheckProviderFactory())
            #endif
        }
        FirebaseApp.configure()
        AppBackendKt.initializeBackend(firebaseEmulatorHost: emulatorHost)
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                // Invite links (homing://invite?...); the shared code ignores anything else.
                .onOpenURL { url in _ = AppBackendKt.openUrl(url: url.absoluteString) }
        }
        .onChange(of: scenePhase, initial: true) { _, phase in
            // A link saved by the share extension (HomingShare) opens the capture screen.
            guard phase == .active else { return }
            if let image = PendingShareInbox.takeImage() {
                _ = ShareImageKt.shareImageData(data: image)
            } else if let text = PendingShareInbox.take() {
                _ = AppBackendKt.shareText(text: text)
            }
        }
    }
}

/// Reads what the share extension saved in the app group (HomingShare/PendingShare.swift writes it).
enum PendingShareInbox {
    private static let key = "pendingShareText"
    private static let imageFile = "pending-share-image"

    private static var group: String? {
        guard let group = Bundle.main.object(forInfoDictionaryKey: "HomingAppGroup") as? String, !group.isEmpty else {
            return nil
        }
        return group
    }

    static func take() -> String? {
        guard let group, let defaults = UserDefaults(suiteName: group), let text = defaults.string(forKey: key)
        else { return nil }
        defaults.removeObject(forKey: key)
        return text
    }

    /// The shared image, removed from the container once read.
    static func takeImage() -> Data? {
        guard let group,
              let file = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)?
                  .appendingPathComponent(imageFile),
              let data = try? Data(contentsOf: file)
        else { return nil }
        try? FileManager.default.removeItem(at: file)
        return data
    }
}
