import Foundation

/// Shared text or an image handed from the share extension to the app through the app group: text in
/// the group's defaults, an image as a file in the group container. The app reads both in iOSApp.swift
/// (PendingShareInbox), using the same key and file name.
enum PendingShare {
    private static let key = "pendingShareText"
    private static let imageFile = "pending-share-image"
    private static let maxLength = 4096
    /// Matches MAX_SOURCE_IMAGE_BYTES in the shared code.
    static let maxImageBytes = 40 * 1024 * 1024

    private static var group: String? {
        guard let group = Bundle.main.object(forInfoDictionaryKey: "HomingAppGroup") as? String, !group.isEmpty else {
            return nil
        }
        return group
    }

    private static var defaults: UserDefaults? { group.flatMap(UserDefaults.init(suiteName:)) }

    static func save(image: Data) -> Bool {
        guard !image.isEmpty, image.count <= maxImageBytes, let group,
              let container = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)
        else { return false }
        do {
            try image.write(to: container.appendingPathComponent(imageFile), options: [.atomic, .completeFileProtection])
            return true
        } catch {
            return false
        }
    }

    static func save(_ text: String) -> Bool {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, let defaults else { return false }
        defaults.set(String(trimmed.prefix(maxLength)), forKey: key)
        return true
    }
}
