package dev.picon.mobile.ondevice.kataribenano

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.picon.mobile.ondevice.kataribenano.app.navigation.AppScreen
import dev.picon.mobile.ondevice.kataribenano.app.navigation.KataribeNanoNavigationState
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguageSelection
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguageState
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import dev.picon.mobile.ondevice.kataribenano.ui.model.CharacterCreationUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.ModelSetupUiState
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import dev.picon.mobile.ondevice.kataribenano.ui.screens.KataribeNanoAppRoot
import dev.picon.mobile.ondevice.kataribenano.ui.theme.ArcaneConsoleTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Controlled screen data: no model or save store is used by this screen fixture.
 * Run in a dedicated AVD: Gradle may uninstall the app and its data after instrumentation. */
class GameplayUiTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(StoryUiState())
    private var width by mutableStateOf(411)
    private var height by mutableStateOf(840)
    private var scale by mutableStateOf(1f)
    private var submitted = 0

    @Test
    fun handsetKeepsNarrativeAndInputVisibleAndDetailsAccessible() {
        compose.setContent { Screen() }
        compose.onNodeWithTag("gameplay-single-pane").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-narrative").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-action-input").performTextReplacement("Inspect the sigil floor")
        compose.onNodeWithText("Send").assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.runOnIdle { assertEquals(1, submitted) }
        compose.onNodeWithText("Details").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNodeWithText("Akira").assertIsDisplayed()
        compose.onNodeWithText("CLOSE").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNodeWithTag("gameplay-action-input").assertTextContains("Inspect the sigil floor")
    }

    @Test
    fun changingWindowLayoutPreservesDraftAndDoesNotSubmit() {
        compose.setContent { Screen() }
        compose.onNodeWithTag("gameplay-action-input").performTextReplacement("Wait for the custodian")
        compose.onNodeWithTag("gameplay-action-input").performTextInputSelection(TextRange(5))
        compose.runOnIdle { width = 960 }
        compose.onNodeWithTag("gameplay-supporting-pane").assertIsDisplayed()
        compose.onNodeWithText("Akira").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-action-input").assertTextContains("Wait for the custodian")
        compose.runOnIdle { height = 300 }
        compose.onNodeWithTag("gameplay-side-composer").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-narrative").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-action-input").assertTextContains("Wait for the custodian")
        compose.runOnIdle {
            width = 411
            height = 840
        }
        compose.onNodeWithTag("gameplay-single-pane").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-action-input").assertTextContains("Wait for the custodian")
        compose.onNodeWithTag("gameplay-action-input").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(5)),
        )
        compose.runOnIdle { assertEquals(0, submitted) }
    }

    @Test
    fun returningFromAWindowThatFitsTheLogRetainsTheReadingEntry() {
        val entries =
            List(8) { index ->
                StoryEntry(
                    id = "reading-$index",
                    type = StoryEntryType.NARRATION,
                    text = "Entry $index: " + "The custodian waits beside the old obsidian gate. ".repeat(8),
                )
            }
        state = state.copy(storyLog = entries)
        compose.setContent { Screen() }
        compose.onNodeWithTag("gameplay-narrative").performScrollToIndex(7)
        compose.onNodeWithText(entries.last().text).assertIsDisplayed()
        compose.runOnIdle {
            width = 960
            height = 1600
        }
        compose.onNodeWithTag("gameplay-supporting-pane").assertIsDisplayed()
        compose.runOnIdle {
            width = 411
            height = 840
        }
        compose.onNodeWithText(entries.last().text).assertIsDisplayed()
    }

    @Test
    fun recreationPreservesDraftAndCursor() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Screen() }
        compose.onNodeWithTag("gameplay-action-input").performTextReplacement("Read the old sigils")
        compose.onNodeWithTag("gameplay-action-input").performTextInputSelection(TextRange(5))
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("gameplay-action-input").assertTextContains("Read the old sigils")
        compose.onNodeWithTag("gameplay-action-input").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(5)),
        )
        compose.runOnIdle { assertEquals(0, submitted) }
    }

    @Test
    fun generationDisablesEditingAndSelectionInsteadOfAcceptingALostDraft() {
        state = state.copy(actionInput = "Inspect the sigil floor", isGeneratingNarration = true)
        compose.setContent { Screen() }
        compose.onNodeWithTag("gameplay-action-input").assertIsNotEnabled()
        compose.onNodeWithTag("gameplay-action-type").assertIsNotEnabled()
        compose.onNodeWithText("Send").assertIsNotEnabled()
        compose.onNodeWithText("NARRATOR GENERATING...").assertIsDisplayed()
        compose.runOnIdle { state = state.copy(isGeneratingNarration = false) }
        compose.onNodeWithTag("gameplay-action-input").assertIsEnabled()
        compose.onNodeWithText("Send").assertIsEnabled()
    }

    @Test
    fun largeTextStillLeavesAReadingViewportAndReachableSend() {
        scale = 2f
        compose.setContent { Screen() }
        compose.onNodeWithTag("gameplay-action-input").assertIsDisplayed()
        compose.onNodeWithText("Send").assertIsDisplayed()
        val viewport = compose.onNodeWithTag("gameplay-narrative").fetchSemanticsNode().boundsInRoot
        assertTrue("Narrative viewport must remain useful at 200% text", viewport.height >= 100f)
    }

    @Composable
    private fun Screen() {
        CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
            ArcaneConsoleTheme {
                Box(modifier = Modifier.requiredSize(width.dp, height.dp)) {
                    KataribeNanoAppRoot(
                        navigationState =
                            KataribeNanoNavigationState(
                                currentScreen = AppScreen.STORY_GAMEPLAY,
                                modelReadinessState = ModelReadinessState.READY,
                                hasCreatedCharacter = true,
                            ),
                        modelSetupState = ModelSetupUiState(),
                        characterCreationState = CharacterCreationUiState(),
                        storyState = state,
                        languageState = AppLanguageState(AppLanguageSelection.ENGLISH, AppLanguage.ENGLISH),
                        currentCharacter =
                            PlayerCharacter.create(
                                name = "Akira",
                                characterClass = CharacterClass.FIGHTER,
                                stats = CharacterStats(10, 10, 10, 10, 10, 10),
                            ),
                        onNavigate = {},
                        onScanModel = {},
                        onLoadModel = {},
                        onDownloadModel = {},
                        onDeleteModel = {},
                        onOpenModelSheet = {},
                        onCloseModelSheet = {},
                        onOpenCharacterSheet = {},
                        onCloseCharacterSheet = {},
                        onCancelCharacterCreation = {},
                        onCharacterNameChange = {},
                        onCharacterClassSelected = {},
                        onRollCharacterStats = {},
                        onCreateCharacter = {},
                        onPendingActionChange = { state = state.withActionInput(it) },
                        onQuickActionSelected = { state = state.withSelectedActionType(it) },
                        onSubmitAction = { submitted++ },
                        onLanguageSelectionChange = {},
                    )
                }
            }
        }
    }
}
