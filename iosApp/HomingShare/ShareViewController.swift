import UIKit
import UniformTypeIdentifiers

/// Receives a listing link or screenshot from the system share sheet. It only stores it in the app group
/// for the Homing app, which opens the capture screen next time it becomes active (share extensions
/// can't open their app). No network access and no Firebase here.
final class ShareViewController: UIViewController {
    private let label = UILabel()
    private let button = UIButton(type: .system)

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .systemBackground
        label.numberOfLines = 0
        label.textAlignment = .center
        label.font = .preferredFont(forTextStyle: .body)
        label.adjustsFontForContentSizeCategory = true
        label.text = NSLocalizedString("share.saving", value: "Salvando…", comment: "")
        button.setTitle(NSLocalizedString("share.done", value: "OK", comment: ""), for: .normal)
        button.titleLabel?.font = .preferredFont(forTextStyle: .headline)
        button.addTarget(self, action: #selector(done), for: .touchUpInside)
        button.isHidden = true
        let stack = UIStackView(arrangedSubviews: [label, button])
        stack.axis = .vertical
        stack.spacing = 16
        stack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.centerYAnchor.constraint(equalTo: view.centerYAnchor),
            stack.leadingAnchor.constraint(equalTo: view.layoutMarginsGuide.leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: view.layoutMarginsGuide.trailingAnchor),
        ])
        Task { await receive() }
    }

    private func receive() async {
        if let image = await sharedImage(), PendingShare.save(image: image) {
            label.text = NSLocalizedString(
                "share.savedImage",
                value: "Imagem guardada. Abra o Homing para escolher a busca e revisar o imóvel.",
                comment: "")
        } else {
            let text = await sharedText()
            let saved = text.map(PendingShare.save) ?? false
            label.text = saved
                ? NSLocalizedString(
                    "share.saved",
                    value: "Link guardado. Abra o Homing para escolher a busca e revisar o imóvel.",
                    comment: "")
                : NSLocalizedString("share.nothing", value: "Não encontramos um link ou imagem para salvar.", comment: "")
        }
        button.isHidden = false
        UIAccessibility.post(notification: .screenChanged, argument: label)
    }

    /// The first shared image's data as stored (the app converts and compresses it).
    private func sharedImage() async -> Data? {
        let items = (extensionContext?.inputItems as? [NSExtensionItem]) ?? []
        guard let provider = items.flatMap({ $0.attachments ?? [] })
            .first(where: { $0.hasItemConformingToTypeIdentifier(UTType.image.identifier) })
        else { return nil }
        return await withCheckedContinuation { continuation in
            _ = provider.loadDataRepresentation(forTypeIdentifier: UTType.image.identifier) { data, _ in
                continuation.resume(returning: data.flatMap { $0.count <= PendingShare.maxImageBytes ? $0 : nil })
            }
        }
    }

    /// The first URL or text among the shared items, plus the page title when the source gives one.
    private func sharedText() async -> String? {
        let items = (extensionContext?.inputItems as? [NSExtensionItem]) ?? []
        for provider in items.flatMap({ $0.attachments ?? [] }) {
            if provider.hasItemConformingToTypeIdentifier(UTType.url.identifier),
               let url = try? await provider.loadItem(forTypeIdentifier: UTType.url.identifier) as? URL,
               url.scheme == "http" || url.scheme == "https" {
                return url.absoluteString
            }
            if provider.hasItemConformingToTypeIdentifier(UTType.plainText.identifier),
               let text = try? await provider.loadItem(forTypeIdentifier: UTType.plainText.identifier) as? String {
                return text
            }
        }
        return nil
    }

    @objc private func done() {
        extensionContext?.completeRequest(returningItems: nil)
    }
}
