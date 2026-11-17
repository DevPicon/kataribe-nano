package dev.picon.mobile.ondevice.kataribenano

import androidx.compose.ui.geometry.Rect
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import dev.picon.mobile.ondevice.kataribenano.ui.window.FoldOrientation
import dev.picon.mobile.ondevice.kataribenano.ui.window.WindowFold

/** Platform translation only. Window coordinates and geometry policy stay explicit. */
internal fun WindowLayoutInfo.toWindowFold(): WindowFold? =
    displayFeatures
        .filterIsInstance<FoldingFeature>()
        .firstOrNull { it.isSeparating || it.occlusionType == FoldingFeature.OcclusionType.FULL }
        ?.let { feature ->
            val bounds = feature.bounds
            WindowFold(
                boundsInWindow =
                    Rect(
                        bounds.left.toFloat(),
                        bounds.top.toFloat(),
                        bounds.right.toFloat(),
                        bounds.bottom.toFloat(),
                    ),
                orientation =
                    if (feature.orientation == FoldingFeature.Orientation.VERTICAL) {
                        FoldOrientation.VERTICAL
                    } else {
                        FoldOrientation.HORIZONTAL
                    },
            )
        }
