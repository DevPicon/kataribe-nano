package dev.picon.mobile.ondevice.kataribenano.ui.screens

internal enum class GameplayLayoutMode {
    SINGLE_PANE,
    SUPPORTING_PANE,
    SIDE_COMPOSER,
}

/** Window constraints already exclude system bars and the IME. No device-name or posture assumption. */
internal fun gameplayLayoutMode(
    widthDp: Float,
    heightDp: Float,
    fontScale: Float,
): GameplayLayoutMode {
    val scale = fontScale.coerceAtLeast(1f)
    val shortWindow = heightDp < 360f * scale
    return when {
        shortWindow && widthDp >= maxOf(600f, 400f * scale + 24f) -> GameplayLayoutMode.SIDE_COMPOSER
        !shortWindow && widthDp >= maxOf(720f, 640f * scale + 24f) -> GameplayLayoutMode.SUPPORTING_PANE
        else -> GameplayLayoutMode.SINGLE_PANE
    }
}
