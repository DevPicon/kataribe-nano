package dev.picon.mobile.ondevice.kataribenano

import android.graphics.Rect
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import dev.picon.mobile.ondevice.kataribenano.ui.window.FoldOrientation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AndroidWindowFoldTest {
    @Test
    fun nonSeparatingFlatCreaseRetainsTheNormalAdaptiveLayout() {
        assertNull(WindowLayoutInfo(listOf(feature(separating = false))).toWindowFold())
        assertNull(WindowLayoutInfo(emptyList()).toWindowFold())
    }

    @Test
    fun separatingCreasePreservesExactPixelBoundsAndOrientation() {
        val fold = WindowLayoutInfo(listOf(feature(separating = true))).toWindowFold()
        assertNotNull(fold)
        assertEquals(FoldOrientation.VERTICAL, fold!!.orientation)
        assertEquals(487f, fold.boundsInWindow.left)
        assertEquals(487f, fold.boundsInWindow.right)
    }

    @Test
    fun fullOcclusionIsRespectedEvenIfTheFeatureDoesNotReportSeparation() {
        val fold = WindowLayoutInfo(listOf(feature(separating = false, occluding = true))).toWindowFold()
        assertNotNull(fold)
    }

    @Test
    fun horizontalFoldMapsToTabletopGeometryWithoutAndroidTypesInSharedUi() {
        val fold = WindowLayoutInfo(listOf(feature(separating = true, horizontal = true))).toWindowFold()
        assertEquals(FoldOrientation.HORIZONTAL, fold!!.orientation)
        assertEquals(487f, fold.boundsInWindow.top)
    }

    private fun feature(
        separating: Boolean,
        occluding: Boolean = false,
        horizontal: Boolean = false,
    ): FoldingFeature =
        object : FoldingFeature {
            override val bounds = if (horizontal) Rect(0, 487, 1000, 487) else Rect(487, 0, 487, 1000)
            override val isSeparating = separating
            override val orientation =
                if (horizontal) FoldingFeature.Orientation.HORIZONTAL else FoldingFeature.Orientation.VERTICAL
            override val occlusionType =
                if (occluding) FoldingFeature.OcclusionType.FULL else FoldingFeature.OcclusionType.NONE
            override val state = if (separating) FoldingFeature.State.HALF_OPENED else FoldingFeature.State.FLAT
        }
}
