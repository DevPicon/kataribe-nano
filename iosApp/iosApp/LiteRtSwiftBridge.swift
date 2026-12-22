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

// Wraps a LiteRT-LM Engine for one model-load lifecycle.
// A fresh Conversation is created per generate() call so the KV-cache never
// accumulates history across turns. The Kotlin narrator sends a fully
// self-contained prompt each turn, so persistent conversation state is both
// unnecessary and harmful (causes context-window overflow after ~4 turns).
// load() is synchronous from Kotlin's perspective; it blocks internally using a semaphore
// until the async Swift actor (Engine) finishes initialization.
final class LiteRtSwiftBridgeSession: NSObject, IosLiteRtBridgeSession {
    private var engine: Engine?
    private let modelPath: String

    init(modelPath: String) {
        self.modelPath = modelPath
    }

    // Returns nil on success, error description string on failure.
    func load() -> String? {
        var capturedEngine: Engine?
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
                capturedEngine = eng
            } catch {
                errorMessage = error.localizedDescription
            }
            semaphore.signal()
        }

        semaphore.wait()
        self.engine = capturedEngine
        return errorMessage
    }

    func generate(prompt: String, responseSchema: String?) -> String {
        guard let eng = engine else { return "" }
        var result = ""
        let semaphore = DispatchSemaphore(value: 0)
        let start = Date()
        print("[LiteRT] generate start — prompt \(prompt.count) chars")

        Task.detached {
            do {
                // Fresh conversation per call: prevents KV-cache accumulation across turns.
                let config = ConversationConfig(enableResponseFormat: responseSchema != nil)
                let conv = try await eng.createConversation(with: config)
                let format = try responseSchema.map { try ResponseFormat.json(schema: $0) }
                let response = try await conv.sendMessage(Message(prompt), responseFormat: format)
                result = response.toString
            } catch {
                let elapsedMs = Int(Date().timeIntervalSince(start) * 1000)
                print("[LiteRT] generate failed — \(error) in \(elapsedMs)ms")
                result = ""
            }
            semaphore.signal()
        }

        semaphore.wait()
        let elapsedMs = Int(Date().timeIntervalSince(start) * 1000)
        if result.isEmpty {
            print("[LiteRT] generate end — empty response in \(elapsedMs)ms")
        } else {
            print("[LiteRT] generate success — response \(result.count) chars in \(elapsedMs)ms")
        }
        return result
    }

    func shutdown() {
        engine = nil
    }
}

// Blocking only on Kotlin's background dispatcher, following the narration bridge contract.
final class EmbeddingSwiftBridgeFactory: NSObject, IosEmbeddingBridgeFactory {
    func session(modelPath: String) -> any IosEmbeddingBridgeSession {
        EmbeddingSwiftBridgeSession(modelPath: modelPath)
    }
}

final class EmbeddingSwiftBridgeSession: NSObject, IosEmbeddingBridgeSession {
    private let modelPath: String
    private var engine: EmbeddingEngine?
    init(modelPath: String) { self.modelPath = modelPath }

    func load() -> String? {
        let semaphore = DispatchSemaphore(value: 0)
        var failure: String?
        Task.detached {
            do {
                let engine = EmbeddingEngine(config: EmbeddingEngineConfig(
                    modelPath: self.modelPath, backend: .cpu(), maxInputLength: 512
                ))
                try await engine.initialize()
                self.engine = engine
            } catch { failure = error.localizedDescription }
            semaphore.signal()
        }
        semaphore.wait()
        return failure
    }

    func compute(text: String) -> String {
        let semaphore = DispatchSemaphore(value: 0)
        var result: [String: Any] = [:]
        Task.detached {
            do {
                guard let engine = self.engine else { throw NSError(domain: "Embedding", code: 1) }
                let response = try await engine.computeEmbedding(
                    contents: [.text(text)], options: EmbeddingOptions(normalize: true, outputSize: 768)
                )
                result = ["vector": response.embedding]
            } catch { result = ["error": error.localizedDescription] }
            semaphore.signal()
        }
        semaphore.wait()
        guard let data = try? JSONSerialization.data(withJSONObject: result),
              let json = String(data: data, encoding: .utf8)
        else { return "{\"error\":\"Invalid embedding response\"}" }
        return json
    }

    func close() {
        let semaphore = DispatchSemaphore(value: 0)
        Task.detached {
            if let engine = self.engine { await engine.close() }
            self.engine = nil
            semaphore.signal()
        }
        semaphore.wait()
    }
}
