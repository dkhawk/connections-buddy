import UIKit
import UniformTypeIdentifiers

/// Share Extension receiving a puzzle screenshot from Photos / NYT Games, saving it to the shared
/// App Group container, and opening the host Connections Buddy app via custom URL scheme.
final class ShareViewController: UIViewController {

    private static let appGroupId = "group.com.sphericalchickens.connectionsbuddy"
    private static let pendingImageKey = "pending_shared_image_filename"
    private static let hostAppURL = URL(string: "connectionsbuddy://import")!

    private var didStartHandling = false

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        guard !didStartHandling else { return }
        didStartHandling = true
        handleSharedItem()
    }

    private func handleSharedItem() {
        guard let items = extensionContext?.inputItems as? [NSExtensionItem] else {
            finish()
            return
        }

        let imageTypeId = UTType.image.identifier
        let attachment = items
            .compactMap(\.attachments)
            .joined()
            .first { $0.hasItemConformingToTypeIdentifier(imageTypeId) }

        guard let attachment else {
            finish()
            return
        }

        attachment.loadItem(forTypeIdentifier: imageTypeId, options: nil) { [weak self] item, _ in
            guard let self else { return }
            let image: UIImage? = {
                switch item {
                case let url as URL:
                    return (try? Data(contentsOf: url)).flatMap(UIImage.init(data:))
                case let uiImage as UIImage:
                    return uiImage
                case let data as Data:
                    return UIImage(data: data)
                default:
                    return nil
                }
            }()

            if let image, let pngData = image.pngData() {
                self.saveToAppGroupAndOpenHost(pngData: pngData)
            } else {
                DispatchQueue.main.async { self.finish() }
            }
        }
    }

    private func saveToAppGroupAndOpenHost(pngData: Data) {
        guard let containerURL = FileManager.default.containerURL(
            forSecurityApplicationGroupIdentifier: Self.appGroupId
        ) else {
            DispatchQueue.main.async { self.finish() }
            return
        }

        let filename = "shared_incoming_\(Int(Date().timeIntervalSince1970 * 1000)).png"
        let destURL = containerURL.appendingPathComponent(filename)

        do {
            try pngData.write(to: destURL, options: .atomic)
            let defaults = UserDefaults(suiteName: Self.appGroupId)
            defaults?.set(filename, forKey: Self.pendingImageKey)
            defaults?.synchronize()
        } catch {
            DispatchQueue.main.async { self.finish() }
            return
        }

        DispatchQueue.main.async {
            self.openHostApp(Self.hostAppURL)
            self.finish()
        }
    }

    private func openHostApp(_ url: URL) {
        let openSelector = NSSelectorFromString("openURL:options:completionHandler:")
        var responder: UIResponder? = self
        while let current = responder {
            if let application = current as? UIApplication, application.responds(to: openSelector) {
                typealias OpenURLMethod = @convention(c) (AnyObject, Selector, URL, [UIApplication.OpenExternalURLOptionsKey: Any], ((Bool) -> Void)?) -> Void
                if let imp = application.method(for: openSelector) {
                    let fn = unsafeBitCast(imp, to: OpenURLMethod.self)
                    fn(application, openSelector, url, [:], nil)
                }
                return
            }
            responder = current.next
        }
    }

    private func finish() {
        extensionContext?.completeRequest(returningItems: nil, completionHandler: nil)
    }
}
