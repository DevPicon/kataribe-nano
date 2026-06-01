package dev.picon.mobile.ondevice.kataribenano

// Runtime gate injected from the iOS entry point before any composable is initialized.
// Call DebugBuild.init(debugEnabled = true/false) from MainViewController before
// ComposeUIViewController runs. Swift callers use #if DEBUG at the call site.
actual object DebugBuild {
    actual val enabled: Boolean get() = _enabled
    private var _enabled: Boolean = false
    fun init(debugEnabled: Boolean) { _enabled = debugEnabled }
}
