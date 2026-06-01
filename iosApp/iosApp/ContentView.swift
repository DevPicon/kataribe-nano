import Shared
import SwiftUI
import UIKit

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Self.Context) -> UIViewController {
        #if DEBUG
        let debugEnabled = true
        #else
        let debugEnabled = false
        #endif
        return MainViewControllerKt.MainViewController(
            bridgeFactory: LiteRtSwiftBridgeFactory(),
            debugEnabled: debugEnabled
        )
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Self.Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea()
    }
}
