// Bridges the LiteRT-LM Swift API to the Kotlin-defined IosLiteRtBridgeFactory /
// IosLiteRtBridgeSession ObjC protocols exported from the Shared KMP framework.
// Swift async/await is bridged synchronously with DispatchSemaphore to match the
// blocking contract expected by IosLiteRtRuntime on the Kotlin side.
//
// API note: LiteRT-LM iOS Swift API is "Early Preview" as of v0.12.0.
// If Engine or Conversation types change, update this file only — no shared code changes needed.

import Foundation
import LiteRTLM
import Shared

// Implements the Kotlin-defined IosLiteRtBridgeFactory protocol.
// Swift name is "IosLiteRtBridgeFactory" (stripped of "Shared" prefix by swift_name attribute).
final class LiteRtSwiftBridgeFactory: NSObject, IosLiteRtBridgeFactory {
    func session(modelPath: String) -> any IosLiteRtBridgeSession {
        LiteRtSwiftBridgeSession(modelPath: modelPath)
    }
}

// Wraps a LiteRT-LM Engine + Conversation pair for one model-load lifecycle.
// load() is synchronous from Kotlin's perspective; it blocks internally using a semaphore
// until the async Swift actor (Engine) finishes initialization.
final class LiteRtSwiftBridgeSession: NSObject, IosLiteRtBridgeSession {
    private var engine: Engine?
    private var conversation: Conversation?
    private let modelPath: String

    init(modelPath: String) {
        self.modelPath = modelPath
    }

    // Returns nil on success, error description string on failure.
    func load() -> String? {
        var capturedEngine: Engine?
        var capturedConversation: Conversation?
        var errorMessage: String?
        let semaphore = DispatchSemaphore(value: 0)

        Task.detached { [modelPath = self.modelPath] in
            do {
                // Resolve a persistent cache directory in Application Support so LiteRT-LM can
                // reuse compiled runtime artifacts (kernels, quantization tables) across launches
                // instead of rebuilding them on every cold load. This is separate from model weight
                // storage, which lives in <Application Support>/models/. Falls back to the system
                // temp directory if Application Support is unavailable.
                let cacheDir: String
                if let appSupport = FileManager.default.urls(
                    for: .applicationSupportDirectory, in: .userDomainMask
                ).first {
                    let cacheURL = appSupport.appendingPathComponent("litert-cache")
                    try? FileManager.default.createDirectory(
                        at: cacheURL,
                        withIntermediateDirectories: true,
                        attributes: nil
                    )
                    cacheDir = cacheURL.path
                } else {
                    cacheDir = NSTemporaryDirectory()
                }
                let config = try EngineConfig(
                    modelPath: modelPath,
                    backend: .cpu(),
                    cacheDir: cacheDir
                )
                let eng = Engine(engineConfig: config)
                try await eng.initialize()
                let conv = try await eng.createConversation()
                capturedEngine = eng
                capturedConversation = conv
            } catch {
                errorMessage = error.localizedDescription
            }
            semaphore.signal()
        }

        semaphore.wait()
        self.engine = capturedEngine
        self.conversation = capturedConversation
        return errorMessage
    }

    func generate(prompt: String) -> String {
        guard let conv = conversation else { return "" }
        var result = ""
        let semaphore = DispatchSemaphore(value: 0)
        let start = Date()
        print("[LiteRT] generate start — prompt \(prompt.count) chars")

        Task.detached {
            do {
                let response = try await conv.sendMessage(Message(prompt))
                result = response.toString
            } catch {
                let ms = Int(Date().timeIntervalSince(start) * 1000)
                print("[LiteRT] generate failed — \(error) in \(ms)ms")
                result = ""
            }
            semaphore.signal()
        }

        semaphore.wait()
        let ms = Int(Date().timeIntervalSince(start) * 1000)
        if result.isEmpty {
            print("[LiteRT] generate end — empty response in \(ms)ms")
        } else {
            print("[LiteRT] generate success — response \(result.count) chars in \(ms)ms")
        }
        return result
    }

    func shutdown() {
        // Conversation handle is owned by the engine at the C level.
        // litert_lm_conversation_delete must run before litert_lm_engine_delete
        // or the handle is a dangling pointer and Conversation.deinit will crash.
        conversation = nil
        engine = nil
    }
}
