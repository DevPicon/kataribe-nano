package dev.picon.mobile.ondevice.kataribenano

// Runtime gate injected from MainActivity before setContent {} runs.
// Call DebugBuild.init(debugEnabled = BuildConfig.DEBUG) in MainActivity.onCreate.
actual object DebugBuild {
    actual val enabled: Boolean get() = _enabled
    private var _enabled: Boolean = false
    fun init(debugEnabled: Boolean) { _enabled = debugEnabled }
}
