package dev.picon.mobile.ondevice.kataribenano.inference

// Public interfaces exported as ObjC protocols in the generated framework.
// Swift code in iosApp implements these to wire the LiteRT-LM Swift API
// into the Kotlin session lifecycle without leaking native details into shared code.
//
// Naming is kept short and ObjC-conflict-free. `load()` avoids `initialize()`
// which collides with the NSObject class method.

interface IosLiteRtBridgeFactory {
    // Returns a session handle for the model at the given file path.
    fun session(modelPath: String): IosLiteRtBridgeSession
}

interface IosLiteRtBridgeSession {
    // Loads the model. Returns null on success, or an error description on failure.
    fun load(): String?
    // Generates a response for the given prompt. Returns empty string on failure.
    fun generate(
        prompt: String,
        responseSchema: String? = null,
    ): String

    // Releases the session and underlying engine resources.
    fun shutdown()
}
