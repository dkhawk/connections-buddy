import PhotosUI
import Shared
import SwiftUI
import UIKit

final class AppBridge: ObservableObject {
    private static let appGroupId = "group.com.sphericalchickens.connectionsbuddy"
    private static let pendingImageKey = "pending_shared_image_filename"

    @Published var isShowingPhotoPicker = false
    let controller: IosAppController

    init() {
        let version = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.2.0"
        let buildDate = "Dec 27, 2026"
        var bridgeRef: AppBridge?
        self.controller = IosAppController(
            appVersion: version,
            buildDate: buildDate,
            onPickImage: {
                DispatchQueue.main.async {
                    bridgeRef?.isShowingPhotoPicker = true
                }
            }
        )
        bridgeRef = self
    }

    func handlePickedImageURL(_ url: URL?) {
        isShowingPhotoPicker = false
        guard let url else { return }
        controller.setIncomingImage(imageRef: url.absoluteString)
    }

    func checkPendingSharedImage() {
        guard let defaults = UserDefaults(suiteName: Self.appGroupId),
              let filename = defaults.string(forKey: Self.pendingImageKey),
              !filename.isEmpty,
              let containerURL = FileManager.default.containerURL(
                  forSecurityApplicationGroupIdentifier: Self.appGroupId
              ) else {
            return
        }

        let sharedURL = containerURL.appendingPathComponent(filename)
        defaults.removeObject(forKey: Self.pendingImageKey)
        defaults.synchronize()

        guard FileManager.default.fileExists(atPath: sharedURL.path) else { return }
        let tempURL = URL(fileURLWithPath: NSTemporaryDirectory()).appendingPathComponent(filename)
        do {
            if FileManager.default.fileExists(atPath: tempURL.path) {
                try FileManager.default.removeItem(at: tempURL)
            }
            try FileManager.default.copyItem(at: sharedURL, to: tempURL)
            try? FileManager.default.removeItem(at: sharedURL)
            controller.setIncomingImage(imageRef: tempURL.absoluteString)
        } catch {
            controller.setIncomingImage(imageRef: sharedURL.absoluteString)
        }
    }
}

struct ContentView: View {
    @StateObject private var bridge = AppBridge()
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        ComposeView(controller: bridge.controller)
            .ignoresSafeArea(.all)
            .sheet(isPresented: $bridge.isShowingPhotoPicker) {
                PhotoPicker { url in
                    bridge.handlePickedImageURL(url)
                }
            }
            .onOpenURL { _ in
                bridge.checkPendingSharedImage()
            }
            .onChange(of: scenePhase) { newPhase in
                if newPhase == .active {
                    bridge.checkPendingSharedImage()
                }
            }
            .onAppear {
                bridge.checkPendingSharedImage()
            }
    }
}

private struct ComposeView: UIViewControllerRepresentable {
    let controller: IosAppController

    func makeUIViewController(context: Context) -> UIViewController {
        controller.createViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

private struct PhotoPicker: UIViewControllerRepresentable {
    let onPicked: (URL?) -> Void

    func makeUIViewController(context: Context) -> PHPickerViewController {
        var config = PHPickerConfiguration()
        config.filter = .images
        config.selectionLimit = 1
        let picker = PHPickerViewController(configuration: config)
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: PHPickerViewController, context: Context) {}

    func makeCoordinator() -> Coordinator {
        Coordinator(onPicked: onPicked)
    }

    final class Coordinator: NSObject, PHPickerViewControllerDelegate {
        let onPicked: (URL?) -> Void

        init(onPicked: @escaping (URL?) -> Void) {
            self.onPicked = onPicked
        }

        func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
            guard let provider = results.first?.itemProvider,
                  provider.canLoadObject(ofClass: UIImage.self) else {
                DispatchQueue.main.async { self.onPicked(nil) }
                return
            }

            provider.loadObject(ofClass: UIImage.self) { object, _ in
                guard let image = object as? UIImage,
                      let pngData = image.pngData() else {
                    DispatchQueue.main.async { self.onPicked(nil) }
                    return
                }
                let filename = "picked_puzzle_\(Int(Date().timeIntervalSince1970 * 1000)).png"
                let tempURL = URL(fileURLWithPath: NSTemporaryDirectory()).appendingPathComponent(filename)
                do {
                    try pngData.write(to: tempURL, options: .atomic)
                    DispatchQueue.main.async { self.onPicked(tempURL) }
                } catch {
                    DispatchQueue.main.async { self.onPicked(nil) }
                }
            }
        }
    }
}
