package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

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

/** Slots stay independent of game logic and native runtime ownership. */
@Composable
internal fun GameplayLayout(
    mode: GameplayLayoutMode,
    modifier: Modifier = Modifier,
    narrativeContent: @Composable () -> Unit,
    composerContent: @Composable () -> Unit,
    supportingContent: @Composable () -> Unit,
) {
    when (mode) {
        GameplayLayoutMode.SINGLE_PANE -> {
            Column(modifier = modifier.testTag("gameplay-single-pane")) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) { narrativeContent() }
                composerContent()
            }
        }

        GameplayLayoutMode.SUPPORTING_PANE -> {
            Row(
                modifier = modifier.testTag("gameplay-supporting-pane"),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) { narrativeContent() }
                    composerContent()
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) { supportingContent() }
            }
        }

        GameplayLayoutMode.SIDE_COMPOSER -> {
            Row(
                modifier = modifier.testTag("gameplay-side-composer"),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) { narrativeContent() }
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 8.dp),
                ) { composerContent() }
            }
        }
    }
}
