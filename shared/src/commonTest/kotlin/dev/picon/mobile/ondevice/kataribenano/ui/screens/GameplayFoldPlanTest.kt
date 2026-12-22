package dev.picon.mobile.ondevice.kataribenano.ui.screens

import androidx.compose.ui.geometry.Rect
import dev.picon.mobile.ondevice.kataribenano.ui.window.FoldOrientation
import dev.picon.mobile.ondevice.kataribenano.ui.window.WindowFold
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameplayFoldPlanTest {
    @Test
    fun bookUsesActualOffCentreHingeAndWindowOriginInsteadOfEqualWeights() {
        val plan =
            assertNotNull(
                gameplayFoldPlan(
                    WindowFold(Rect(900f, 0f, 960f, 2000f), FoldOrientation.VERTICAL),
                    Rect(100f, 60f, 1900f, 1260f),
                    2f,
                    1f,
                ),
            )
        assertEquals(FoldPresentation.BOOK, plan.presentation)
        assertEquals(Rect(0f, 0f, 776f, 1200f), plan.primary)
        assertEquals(Rect(884f, 0f, 1800f, 1200f), plan.secondary)
    }

    @Test
    fun zeroWidthSeparatingCreaseStillHasClearanceOnBothSides() {
        val plan =
            assertNotNull(
                gameplayFoldPlan(
                    WindowFold(Rect(500f, 0f, 500f, 1000f), FoldOrientation.VERTICAL),
                    Rect(0f, 48f, 1000f, 900f),
                    1f,
                    1f,
                ),
            )
        assertEquals(488f, plan.primary.right)
        assertEquals(512f, assertNotNull(plan.secondary).left)
    }

    @Test
    fun smallOrLargeTextPanesUseTheLargerRegionWithoutCrossingTheHinge() {
        val fold = WindowFold(Rect(250f, 0f, 280f, 1500f), FoldOrientation.VERTICAL)
        val viewport = Rect(0f, 50f, 1000f, 1000f)
        val small = assertNotNull(gameplayFoldPlan(fold, viewport, 1f, 1f))
        assertEquals(FoldPresentation.SINGLE_REGION, small.presentation)
        assertEquals(Rect(292f, 0f, 1000f, 950f), small.primary)
        assertNull(small.secondary)
        val scaled =
            assertNotNull(
                gameplayFoldPlan(
                    WindowFold(Rect(500f, 0f, 500f, 1500f), FoldOrientation.VERTICAL),
                    viewport,
                    1f,
                    2f,
                ),
            )
        assertEquals(FoldPresentation.SINGLE_REGION, scaled.presentation)
        assertTrue(scaled.primary.right < 500f)
    }

    @Test
    fun tabletopAccountsForTheContentInsetAndHingeThickness() {
        val plan =
            assertNotNull(
                gameplayFoldPlan(
                    WindowFold(Rect(0f, 648f, 1000f, 672f), FoldOrientation.HORIZONTAL),
                    Rect(0f, 48f, 1000f, 1300f),
                    1f,
                    1f,
                ),
            )
        assertEquals(FoldPresentation.TABLETOP, plan.presentation)
        assertEquals(Rect(0f, 0f, 1000f, 588f), plan.primary)
        assertEquals(Rect(0f, 636f, 1000f, 1252f), plan.secondary)
    }

    @Test
    fun imeThatLeavesOnlyASliverBelowTheFoldMovesAllControlsToTheSafeUpperRegion() {
        val plan =
            assertNotNull(
                gameplayFoldPlan(
                    WindowFold(Rect(0f, 648f, 1000f, 672f), FoldOrientation.HORIZONTAL),
                    Rect(0f, 48f, 1000f, 700f),
                    1f,
                    1f,
                ),
            )
        assertEquals(FoldPresentation.SINGLE_REGION, plan.presentation)
        assertEquals(588f, plan.primary.bottom)
        assertNull(plan.secondary)
    }

    @Test
    fun aFoldBehindTheImeOrOutsideTheWindowDoesNotSplitTheVisibleViewport() {
        val viewport = Rect(0f, 48f, 1000f, 620f)
        assertNull(
            gameplayFoldPlan(
                WindowFold(Rect(0f, 648f, 1000f, 672f), FoldOrientation.HORIZONTAL),
                viewport,
                1f,
                1f,
            ),
        )
        assertNull(
            gameplayFoldPlan(
                WindowFold(Rect(1200f, 0f, 1200f, 1500f), FoldOrientation.VERTICAL),
                viewport,
                1f,
                1f,
            ),
        )
        assertNull(gameplayFoldPlan(null, viewport, 1f, 1f))
    }

    @Test
    fun edgeOcclusionKeepsContentInTheRemainingRegion() {
        val plan =
            assertNotNull(
                gameplayFoldPlan(
                    WindowFold(Rect(0f, 0f, 30f, 1500f), FoldOrientation.VERTICAL),
                    Rect(0f, 60f, 1000f, 900f),
                    1f,
                    1f,
                ),
            )
        assertEquals(Rect(42f, 0f, 1000f, 840f), plan.primary)
    }

    @Test
    fun invalidOrNonSpanningFeaturesDoNotCreateNegativeOrImaginaryPanes() {
        val viewport = Rect(0f, 0f, 1000f, 900f)
        for (bounds in listOf(
            Rect(600f, 0f, 500f, 900f),
            Rect(Float.NaN, 0f, 500f, 900f),
            Rect(500f, 100f, 500f, 800f),
        )) {
            assertNull(gameplayFoldPlan(WindowFold(bounds, FoldOrientation.VERTICAL), viewport, 1f, 1f))
        }
    }
}
