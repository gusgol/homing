import UIKit
import UniformTypeIdentifiers

/// Receives a listing link from the system share sheet. It only stores the shared text in the app group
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
        let text = await sharedText()
        let saved = text.map(PendingShare.save) ?? false
        label.text = saved
            ? NSLocalizedString(
                "share.saved",
                value: "Link guardado. Abra o Homing para escolher a busca e revisar o imóvel.",
                comment: "")
            : NSLocalizedString("share.nothing", value: "Não encontramos um link para salvar.", comment: "")
        button.isHidden = false
        UIAccessibility.post(notification: .screenChanged, argument: label)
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
