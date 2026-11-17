package dev.picon.mobile.ondevice.kataribenano.ui.screens

import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameplayLayoutTest {
    @Test
    fun handsetRetainsSingleReadingPaneWithOrWithoutIme() {
        assertEquals(GameplayLayoutMode.SINGLE_PANE, gameplayLayoutMode(411f, 780f, 1f))
        assertEquals(GameplayLayoutMode.SINGLE_PANE, gameplayLayoutMode(411f, 430f, 1f))
        assertEquals(GameplayLayoutMode.SINGLE_PANE, gameplayLayoutMode(411f, 430f, 2f))
    }

    @Test
    fun sufficientlyWideAndTallWindowShowsSupportButNarrowMultiWindowDoesNot() {
        assertEquals(GameplayLayoutMode.SUPPORTING_PANE, gameplayLayoutMode(720f, 700f, 1f))
        assertEquals(GameplayLayoutMode.SINGLE_PANE, gameplayLayoutMode(719f, 700f, 1f))
        assertEquals(GameplayLayoutMode.SINGLE_PANE, gameplayLayoutMode(500f, 900f, 1f))
    }

    @Test
    fun shortWideWindowMovesComposerBesideNarrativeRatherThanConsumingItsHeight() {
        assertEquals(GameplayLayoutMode.SIDE_COMPOSER, gameplayLayoutMode(914f, 290f, 1f))
        assertEquals(GameplayLayoutMode.SIDE_COMPOSER, gameplayLayoutMode(914f, 140f, 1f))
        assertEquals(GameplayLayoutMode.SIDE_COMPOSER, gameplayLayoutMode(914f, 290f, 2f))
    }

    @Test
    fun textScalingRequiresMoreSpaceInsteadOfShrinkingText() {
        assertEquals(GameplayLayoutMode.SUPPORTING_PANE, gameplayLayoutMode(800f, 900f, 1f))
        assertEquals(GameplayLayoutMode.SINGLE_PANE, gameplayLayoutMode(800f, 900f, 2f))
        assertEquals(GameplayLayoutMode.SUPPORTING_PANE, gameplayLayoutMode(1440f, 1000f, 2f))
    }

    @Test
    fun keyboardHeightCanSwitchWideWindowToSideComposer() {
        assertEquals(GameplayLayoutMode.SUPPORTING_PANE, gameplayLayoutMode(960f, 600f, 1f))
        assertEquals(GameplayLayoutMode.SIDE_COMPOSER, gameplayLayoutMode(960f, 300f, 1f))
    }

    @Test
    fun allActionLabelsExistInEachSupportedLanguage() {
        AppLanguage.entries.forEach { language ->
            val labels = GameplayLabels.forLanguage(language)
            assertEquals(ActionType.entries.size, labels.actionNames.size)
            ActionType.entries.forEach { assertTrue(labels.actionName(it).isNotBlank()) }
        }
        assertEquals("Inspeccionar", GameplayLabels.forLanguage(AppLanguage.SPANISH).actionName(ActionType.INSPECT))
    }
}
