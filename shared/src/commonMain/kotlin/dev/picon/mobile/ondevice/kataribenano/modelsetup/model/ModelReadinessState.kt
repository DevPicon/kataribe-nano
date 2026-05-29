package dev.picon.mobile.ondevice.kataribenano.modelsetup.model

enum class ModelReadinessState {
    UNKNOWN,
    MISSING,
    DOWNLOADING,
    DOWNLOADED,
    VERIFYING,
    VERIFIED,
    LOADING,
    READY,
    ERROR,
}
