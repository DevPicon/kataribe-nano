package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.ui.geometry.Rect
import dev.picon.mobile.ondevice.kataribenano.ui.window.FoldOrientation
import dev.picon.mobile.ondevice.kataribenano.ui.window.WindowFold

internal enum class FoldPresentation { BOOK, TABLETOP, SINGLE_REGION }

/** Pane rectangles are local viewport pixels, not percentages of the device screen. */
internal data class GameplayFoldPlan(
    val presentation: FoldPresentation,
    val primary: Rect,
    val secondary: Rect? = null,
)

internal fun gameplayFoldPlan(
    fold: WindowFold?,
    viewport: Rect,
    density: Float,
    fontScale: Float,
): GameplayFoldPlan? {
    if (fold == null || viewport.width <= 0f || viewport.height <= 0f || density <= 0f) return null
    val bounds = fold.boundsInWindow
    if (!bounds.validFoldBounds()) return null
    val gap = 12f * density
    val vertical = fold.orientation == FoldOrientation.VERTICAL
    val start = if (vertical) bounds.left - viewport.left else bounds.top - viewport.top
    val end = if (vertical) bounds.right - viewport.left else bounds.bottom - viewport.top
    val extent = if (vertical) viewport.width else viewport.height
    // Entire feature is behind the IME, outside this window, or not a spanning fold.
    if (!fold.spans(viewport) || end < 0f || start > extent) return null
    val firstEnd = (start - gap).coerceIn(0f, extent)
    val secondStart = (end + gap).coerceIn(0f, extent)
    val first =
        if (vertical) {
            Rect(0f, 0f, firstEnd, viewport.height)
        } else {
            Rect(0f, 0f, viewport.width, firstEnd)
        }
    val second =
        if (vertical) {
            Rect(secondStart, 0f, viewport.width, viewport.height)
        } else {
            Rect(0f, secondStart, viewport.width, viewport.height)
        }
    return presentationForRegions(first, second, fold.orientation, density, fontScale)
}

private fun presentationForRegions(
    first: Rect,
    second: Rect,
    orientation: FoldOrientation,
    density: Float,
    fontScale: Float,
): GameplayFoldPlan {
    val vertical = orientation == FoldOrientation.VERTICAL
    val minimum = (if (vertical) 320f else 144f) * fontScale.coerceAtLeast(1f) * density
    val firstExtent = if (vertical) first.width else first.height
    val secondExtent = if (vertical) second.width else second.height
    return if (firstExtent >= minimum && secondExtent >= minimum) {
        GameplayFoldPlan(if (vertical) FoldPresentation.BOOK else FoldPresentation.TABLETOP, first, second)
    } else {
        GameplayFoldPlan(FoldPresentation.SINGLE_REGION, if (firstExtent >= secondExtent) first else second)
    }
}

private fun Rect.validFoldBounds(): Boolean =
    listOf(left, top, right, bottom).all { it.isFinite() } && left <= right && top <= bottom

private fun WindowFold.spans(viewport: Rect): Boolean =
    if (orientation == FoldOrientation.VERTICAL) {
        boundsInWindow.top <= viewport.top && boundsInWindow.bottom >= viewport.bottom
    } else {
        boundsInWindow.left <= viewport.left && boundsInWindow.right >= viewport.right
    }
