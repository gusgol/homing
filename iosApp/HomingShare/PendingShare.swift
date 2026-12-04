import Foundation

/// Shared text handed from the share extension to the app through the app group's defaults.
/// The app reads the same key in iOSApp.swift (PendingShareInbox).
enum PendingShare {
    private static let key = "pendingShareText"
    private static let maxLength = 4096

    private static var defaults: UserDefaults? {
        guard let group = Bundle.main.object(forInfoDictionaryKey: "HomingAppGroup") as? String, !group.isEmpty else {
            return nil
        }
        return UserDefaults(suiteName: group)
    }

    static func save(_ text: String) -> Bool {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, let defaults else { return false }
        defaults.set(String(trimmed.prefix(maxLength)), forKey: key)
        return true
    }
}
