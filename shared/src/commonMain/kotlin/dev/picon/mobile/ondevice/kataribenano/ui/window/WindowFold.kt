package dev.picon.mobile.ondevice.kataribenano.ui.window

import androidx.compose.ui.geometry.Rect

/** A separating or occluding fold, in application-window pixels. Null means no partition. */
data class WindowFold(
    val boundsInWindow: Rect,
    val orientation: FoldOrientation,
)

enum class FoldOrientation { VERTICAL, HORIZONTAL }
