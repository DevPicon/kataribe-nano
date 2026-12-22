package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

private data class GameplayRegions(
    val reading: Rect,
    val supporting: Rect?,
    val controls: Rect,
    val composerMaxFraction: Float = 0.6f,
)

/** All three subtrees keep the same parent: IME/posture changes move placement, never the input's focus owner. */
@Composable
internal fun GameplayWindowLayout(
    mode: GameplayLayoutMode,
    foldPlan: GameplayFoldPlan?,
    modifier: Modifier = Modifier,
    headerContent: @Composable () -> Unit,
    narrativeContent: @Composable () -> Unit,
    composerContent: @Composable () -> Unit,
    supportingContent: @Composable () -> Unit,
) {
    val density = LocalDensity.current.density
    val showSupport = foldPlan?.secondary != null || (foldPlan == null && mode == GameplayLayoutMode.SUPPORTING_PANE)
    val tag =
        foldPlan?.let { "gameplay-fold-${it.presentation.name.lowercase()}" } ?: when (mode) {
            GameplayLayoutMode.SINGLE_PANE -> "gameplay-single-pane"
            GameplayLayoutMode.SUPPORTING_PANE -> "gameplay-supporting-pane"
            GameplayLayoutMode.SIDE_COMPOSER -> "gameplay-side-composer"
        }
    Layout(
        modifier = modifier.testTag(tag),
        content = {
            Column(modifier = Modifier.clipToBounds().testTag("gameplay-fold-primary")) {
                headerContent()
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) { narrativeContent() }
            }
            Box(
                modifier =
                    Modifier.clipToBounds().then(
                        if (showSupport) Modifier.testTag("gameplay-fold-secondary") else Modifier,
                    ),
            ) {
                if (showSupport) supportingContent()
            }
            Box(modifier = Modifier.fillMaxWidth().clipToBounds().verticalScroll(rememberScrollState())) {
                composerContent()
            }
        },
    ) { children, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val regions = gameplayRegions(foldPlan, mode, width.toFloat(), height.toFloat(), density)
        val controls = regions.controls
        val composer =
            children[2].measure(
                Constraints(
                    minWidth = controls.width.roundToInt(),
                    maxWidth = controls.width.roundToInt(),
                    maxHeight = (controls.height * regions.composerMaxFraction).roundToInt().coerceAtLeast(0),
                ),
            )
        val reading = regions.reading.withoutComposer(controls, composer.height)
        val primary = children[0].measure(Constraints.fixed(reading.width.roundToInt(), reading.height.roundToInt()))
        val supporting = regions.supporting?.withoutComposer(controls, composer.height)
        val support =
            supporting?.let {
                children[1].measure(
                    Constraints.fixed(it.width.roundToInt(), it.height.roundToInt()),
                )
            }
        layout(width, height) {
            // Absolute placement: the fold rectangle is physical window geometry, including on RTL devices.
            primary.place(reading.left.roundToInt(), reading.top.roundToInt())
            if (support != null &&
                supporting != null
            ) {
                support.place(supporting.left.roundToInt(), supporting.top.roundToInt())
            }
            composer.place(controls.left.roundToInt(), controls.bottom.roundToInt() - composer.height)
        }
    }
}

private fun gameplayRegions(
    fold: GameplayFoldPlan?,
    mode: GameplayLayoutMode,
    width: Float,
    height: Float,
    density: Float,
): GameplayRegions {
    val padding = 16f * density
    if (fold != null) {
        val reading = fold.primary.insetHorizontally(padding)
        val supporting = fold.secondary?.insetHorizontally(padding)
        val controls = if (fold.presentation == FoldPresentation.TABLETOP) supporting!! else reading
        return GameplayRegions(reading, supporting, controls)
    }
    val full = Rect(0f, 0f, width, height).insetHorizontally(padding)
    if (mode == GameplayLayoutMode.SINGLE_PANE) return GameplayRegions(full, null, full)
    val gap = (if (mode == GameplayLayoutMode.SUPPORTING_PANE) 24f else 16f) * density
    val mid = (full.left + full.right) / 2f
    val first = Rect(full.left, 0f, (mid - gap / 2f).coerceAtLeast(full.left), height)
    val second = Rect((mid + gap / 2f).coerceAtMost(full.right), 0f, full.right, height)
    return if (mode == GameplayLayoutMode.SUPPORTING_PANE) {
        GameplayRegions(first, second, first)
    } else {
        GameplayRegions(first, null, second, composerMaxFraction = 1f)
    }
}

private fun Rect.insetHorizontally(padding: Float): Rect {
    val inset = padding.coerceAtMost(width / 2f)
    return Rect(left + inset, top, right - inset, bottom)
}

private fun Rect.withoutComposer(
    controls: Rect,
    composerHeight: Int,
): Rect = if (this == controls) copy(bottom = (bottom - composerHeight).coerceAtLeast(top)) else this
