package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** The parent positions every pane from the actual fold; equal weights would cross off-centre hinges. */
@Composable
internal fun GameplayFoldLayout(
    plan: GameplayFoldPlan,
    modifier: Modifier = Modifier,
    headerContent: @Composable () -> Unit,
    narrativeContent: @Composable () -> Unit,
    composerContent: @Composable () -> Unit,
    supportingContent: @Composable () -> Unit,
) {
    Box(modifier = modifier.testTag("gameplay-fold-${plan.presentation.name.lowercase()}")) {
        FoldPane(bounds = plan.primary, tag = "gameplay-fold-primary") {
            Column(modifier = Modifier.fillMaxSize()) {
                headerContent()
                if (plan.presentation == FoldPresentation.TABLETOP) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) { narrativeContent() }
                } else {
                    FoldControlPane(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        readingContent = narrativeContent,
                        composerContent = composerContent,
                    )
                }
            }
        }
        plan.secondary?.let { bounds ->
            FoldPane(bounds = bounds, tag = "gameplay-fold-secondary") {
                if (plan.presentation == FoldPresentation.TABLETOP) {
                    FoldControlPane(
                        modifier = Modifier.fillMaxSize(),
                        readingContent = supportingContent,
                        composerContent = composerContent,
                    )
                } else {
                    supportingContent()
                }
            }
        }
    }
}

@Composable
private fun FoldPane(
    bounds: Rect,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current.density
    Box(
        modifier =
            modifier
                .absoluteOffset(x = (bounds.left / density).dp, y = (bounds.top / density).dp)
                .size(width = (bounds.width / density).dp, height = (bounds.height / density).dp)
                .clipToBounds()
                .testTag(tag)
                .padding(horizontal = 16.dp),
    ) { content() }
}

/** Bounded scrolling keeps send reachable without letting large text consume the reading region. */
@Composable
private fun FoldControlPane(
    modifier: Modifier = Modifier,
    readingContent: @Composable () -> Unit,
    composerContent: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier) {
        val composerHeight = maxHeight * 0.6f
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) { readingContent() }
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = composerHeight)
                        .verticalScroll(rememberScrollState()),
            ) { composerContent() }
        }
    }
}
