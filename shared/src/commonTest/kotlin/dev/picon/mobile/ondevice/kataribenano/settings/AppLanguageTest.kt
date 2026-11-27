package dev.picon.mobile.ondevice.kataribenano.settings

import dev.picon.mobile.ondevice.kataribenano.narration.engine.FakeLocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppLanguageTest {
    @Test
    fun selectionStoreRoundTripsTheAppOnlyChoice() {
        val store = InMemoryLanguageStore()

        store.writeSelection(AppLanguageSelection.PORTUGUESE_BRAZIL)

        assertEquals(AppLanguageSelection.PORTUGUESE_BRAZIL, store.readSelection())
    }

    @Test
    fun systemSelectionFollowsSupportedLanguagePrefix() {
        assertEquals(AppLanguage.SPANISH, AppLanguageSelection.SYSTEM.resolve("es-CL"))
        assertEquals(AppLanguage.PORTUGUESE_BRAZIL, AppLanguageSelection.SYSTEM.resolve("pt-PT"))
        assertEquals(AppLanguage.ENGLISH, AppLanguageSelection.SYSTEM.resolve("de-DE"))
    }

    @Test
    fun unknownPersistedSelectionSafelyFallsBackToSystem() {
        assertEquals(AppLanguageSelection.SYSTEM, AppLanguageSelection.fromPersistedValue("future"))
        assertEquals(AppLanguageSelection.SYSTEM, AppLanguageSelection.fromPersistedValue(null))
    }

    @Test
    fun catalogsExposeDistinctSettingsVocabulary() {
        val english = AppStrings.forLanguage(AppLanguage.ENGLISH)
        val spanish = AppStrings.forLanguage(AppLanguage.SPANISH)
        val portuguese = AppStrings.forLanguage(AppLanguage.PORTUGUESE_BRAZIL)

        assertEquals("Language", english.language)
        assertEquals("Idioma", spanish.language)
        assertEquals("Idioma", portuguese.language)
        assertTrue(english.startGame != spanish.startGame)
        assertTrue(spanish.startGame != portuguese.startGame)
    }

    @Test
    fun narrationPromptCarriesSelectedLanguageInstruction() =
        kotlinx.coroutines.test.runTest {
            val resolution =
                SceneResolutionResult(
                    action = PlayerAction(type = ActionType.INSPECT, rawInput = "look"),
                    success = true,
                    mechanicalSummary = "The lock is old.",
                )
            val output =
                NarrationOrchestrator(
                    narrator = FakeLocalNarrator(),
                    languageProvider = { AppLanguage.SPANISH },
                ).narrate(resolution)

            assertTrue(output.prompt.contains("rendered in es"))
            assertTrue(output.text.contains("Resultado confirmado"))
        }

    private class InMemoryLanguageStore : AppLanguageStore {
        private var selection = AppLanguageSelection.SYSTEM

        override fun readSelection(): AppLanguageSelection = selection

        override fun writeSelection(selection: AppLanguageSelection) {
            this.selection = selection
        }
    }
}
