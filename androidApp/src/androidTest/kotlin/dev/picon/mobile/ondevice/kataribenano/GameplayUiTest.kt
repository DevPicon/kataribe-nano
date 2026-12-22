package dev.picon.mobile.ondevice.kataribenano

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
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
import dev.picon.mobile.ondevice.kataribenano.ui.window.FoldOrientation
import dev.picon.mobile.ondevice.kataribenano.ui.window.WindowFold
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Controlled screen data: no model or save store is used by this screen fixture.
 * Run in a dedicated AVD: Gradle may uninstall the app and its data after instrumentation. */
class GameplayUiTest {
    private var retried = 0
    private var screen by mutableStateOf(AppScreen.STORY_GAMEPLAY)

    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(StoryUiState())
    private var width by mutableStateOf(411)
    private var height by mutableStateOf(840)
    private var scale by mutableStateOf(1f)
    private var submitted = 0
    private var fold by mutableStateOf<WindowFold?>(null)
    private var viewportInWindow = Rect.Zero
    private var realWindow = false
    private var imeBottom = 0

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
    fun confirmedClueIsDisplayedBeforeLongNarration() {
        val clue = "Confirmed clue: A brass key opens the sealed obsidian gate."
        val ending =
            listOf(
                StoryEntry(id = "confirmed-clue:brass-key", type = StoryEntryType.SYSTEM_PROMPT, text = clue),
                StoryEntry(
                    id = "long-narration",
                    type = StoryEntryType.NARRATION,
                    text = "The narrator looks elsewhere. ".repeat(60),
                ),
            )
        state = state.copy(storyLog = state.storyLog + ending)
        compose.setContent { Screen() }
        compose.onNodeWithText(clue).assertIsDisplayed()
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
    fun narrationFailureOffersRetryAndKeepsDraftEditable() {
        state =
            state.copy(
                actionInput = "Unsent draft",
                turnWork =
                    pendingWork().copy(
                        phase = dev.picon.mobile.ondevice.kataribenano.ui.model.TurnPhase.NARRATION_FAILED,
                    ),
            )
        compose.setContent { Screen() }
        compose.onNodeWithText("Narration paused. Retry the same roll.").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-retry").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNodeWithTag("gameplay-action-input").performTextReplacement("Edited after failure")
        compose.onNodeWithTag("gameplay-send").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(1, retried)
            assertEquals(0, submitted)
        }
        compose.onNodeWithTag("gameplay-action-input").assertTextContains("Edited after failure")
    }

    @Test
    fun saveFailureOffersSaveRetryAndMenuExplainsPendingSession() {
        state =
            state.copy(
                turnWork =
                    pendingWork().copy(
                        phase = dev.picon.mobile.ondevice.kataribenano.ui.model.TurnPhase.SAVE_FAILED,
                    ),
            )
        compose.setContent { Screen() }
        compose.onNodeWithText("Could not save. Retry saving this turn.").assertIsDisplayed()
        compose.onNodeWithText("Retry save").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.runOnIdle { screen = AppScreen.MAIN_MENU }
        compose
            .onNodeWithText(
                "This turn is pending in this session. Character changes are locked; model repair is " +
                    "available after a narration error.",
            ).assertIsDisplayed()
        compose.runOnIdle { screen = AppScreen.STORY_GAMEPLAY }
        compose.onNodeWithText("Retry save").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, retried) }
    }

    @Test
    fun elapsedTimerUsesSessionClockAcrossScreenReentry() {
        val clock = kotlin.time.TestTimeSource()
        state = state.copy(turnWork = pendingWork(clock))
        compose.setContent { Screen() }
        compose.onNodeWithTag("gameplay-elapsed").assertTextContains("Elapsed: 0:00")
        compose.runOnIdle {
            clock += kotlin.time.Duration.parse("65s")
            screen = AppScreen.MAIN_MENU
        }
        compose.runOnIdle { screen = AppScreen.STORY_GAMEPLAY }
        compose.onNodeWithTag("gameplay-elapsed").assertTextContains("Elapsed: 1:05")
    }

    @Test
    fun generationAllowsNextDraftButBlocksSending() {
        state = state.copy(actionInput = "Inspect the sigil floor", turnWork = pendingWork())
        compose.setContent { Screen() }
        compose.onNodeWithTag("gameplay-action-input").assertIsEnabled()
        compose.onNodeWithTag("gameplay-action-type").assertIsEnabled()
        compose.onNodeWithText("Send").assertIsNotEnabled()
        compose.onNodeWithText("Narrating on this device").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-action-input").performTextReplacement("Next draft")
        compose.onNodeWithText("Custom: Inspect the floor").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-action-input").assertTextContains("Next draft")
        compose.runOnIdle { state = state.copy(turnWork = null) }
        compose.onNodeWithTag("gameplay-action-input").assertIsEnabled()
        compose.onNodeWithText("Send").assertIsEnabled()
    }

    @Test
    fun waitingAndRetryControlsRemainReachableAtLargeText() {
        scale = 2f
        state =
            state.copy(
                actionInput = "Retain this draft",
                turnWork =
                    pendingWork().copy(
                        phase = dev.picon.mobile.ondevice.kataribenano.ui.model.TurnPhase.NARRATION_FAILED,
                    ),
            )
        compose.setContent { Screen() }
        compose.onNodeWithTag("gameplay-retry").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithTag("gameplay-action-input")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
        compose
            .onNodeWithTag("gameplay-send")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsNotEnabled()
        val viewport = compose.onNodeWithTag("gameplay-narrative").fetchSemanticsNode().boundsInRoot
        assertTrue("Reading space remains bounded above the waiting composer", viewport.height >= 100f)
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

    @Test
    fun bookKeepsHeaderStoryAndDraftOnTheCorrectSideOfAnOffCentreHinge() {
        width = 960
        compose.setContent { Screen() }
        compose.onNodeWithTag("gameplay-action-input").performTextReplacement("Wait beside the sigils")
        compose.onNodeWithTag("gameplay-action-input").performTextInputSelection(TextRange(5))
        compose.runOnIdle { fold = verticalFold() }
        compose.onNodeWithTag("gameplay-fold-book").assertIsDisplayed()
        for (tag in listOf("gameplay-header", "gameplay-narrative", "gameplay-action-input", "gameplay-send")) {
            assertAvoidsFold(tag)
        }
        compose.onNodeWithTag("gameplay-action-input").assertTextContains("Wait beside the sigils")
        compose.runOnIdle { fold = horizontalFold() }
        compose.onNodeWithTag("gameplay-fold-tabletop").assertIsDisplayed()
        assertAvoidsFold("gameplay-narrative")
        assertAvoidsFold("gameplay-action-input")
        compose.runOnIdle { state = state.copy(turnWork = pendingWork()) }
        compose.onNodeWithTag("gameplay-action-input").assertIsEnabled()
        compose.onNodeWithTag("gameplay-action-type").assertIsEnabled()
        compose.onNodeWithTag("gameplay-send").assertIsNotEnabled()
        compose.runOnIdle {
            state =
                state.copy(
                    turnWork = null,
                    storyLog =
                        state.storyLog +
                            StoryEntry(
                                id = "after-fold",
                                type = StoryEntryType.NARRATION,
                                text = "New narration after folding.",
                            ),
                )
        }
        compose.onNodeWithText("New narration after folding.").assertIsDisplayed()
        compose.runOnIdle { fold = null }
        compose.onNodeWithTag("gameplay-action-input").assertIsEnabled()
        compose.onNodeWithTag("gameplay-action-input").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(5)),
        )
        compose.runOnIdle { assertEquals(0, submitted) }
    }

    @Test
    fun tabletopPlacesReadingAboveAndControlsBelowTheFold() {
        width = 960
        height = 1000
        compose.setContent { Screen() }
        compose.runOnIdle { fold = horizontalFold() }
        compose.onNodeWithTag("gameplay-fold-tabletop").assertIsDisplayed()
        val crease = fold!!.boundsInWindow
        assertTrue(
            compose
                .onNodeWithTag("gameplay-narrative")
                .fetchSemanticsNode()
                .boundsInWindow.bottom < crease.top,
        )
        assertTrue(
            compose
                .onNodeWithTag("gameplay-action-input")
                .fetchSemanticsNode()
                .boundsInWindow.top > crease.bottom,
        )
        assertAvoidsFold("gameplay-header")
        assertAvoidsFold("gameplay-send")
    }

    @Test
    fun largeTextUsesOneSafeRegionRatherThanCombiningSpaceAcrossTheHinge() {
        width = 960
        scale = 2f
        state = state.copy(actionInput = "Read the inscriptions")
        compose.setContent { Screen() }
        compose.runOnIdle { fold = verticalFold() }
        compose.onNodeWithTag("gameplay-fold-single_region").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-fold-secondary").assertDoesNotExist()
        assertAvoidsFold("gameplay-header")
        assertAvoidsFold("gameplay-action-input")
        compose.onNodeWithTag("gameplay-send").assertIsDisplayed()
    }

    @Test
    fun foldedMenusAndDetailsStayInTheReadingOrComposerRegion() {
        width = 960
        compose.setContent { Screen() }
        compose.onNodeWithTag("gameplay-action-input").performTextReplacement("Inspect the gate")
        compose.runOnIdle { fold = verticalFold() }
        compose.onNodeWithTag("gameplay-action-type").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNodeWithText("Inspect").performScrollTo().assertIsDisplayed()
        assertAvoidsFold("gameplay-inline-action-menu")
        compose.onNodeWithText("Inspect").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNodeWithText("Details").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNodeWithTag("gameplay-tool-panel").assertIsDisplayed()
        assertAvoidsFold("gameplay-tool-panel")
        compose.runOnIdle { fold = horizontalFold() }
        assertAvoidsFold("gameplay-tool-panel")
        Espresso.pressBack()
        compose.onNodeWithTag("gameplay-tool-panel").assertDoesNotExist()
        compose.onNodeWithContentDescription("Tools").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNodeWithText("PROMPT").performScrollTo().assertIsDisplayed()
        assertAvoidsFold("gameplay-inline-tools-menu")
        Espresso.pressBack()
        compose.onNodeWithTag("gameplay-inline-tools-menu").assertDoesNotExist()
        compose.onNodeWithTag("gameplay-action-input").assertTextContains("Inspect the gate")
    }

    @Test
    fun tabletopImeKeepsFocusAndBackCanDismissTheKeyboard() {
        realWindow = true
        compose.setContent { Screen() }
        compose.runOnIdle {
            fold =
                WindowFold(
                    Rect(
                        viewportInWindow.left,
                        viewportInWindow.center.y,
                        viewportInWindow.right,
                        viewportInWindow.center.y,
                    ),
                    FoldOrientation.HORIZONTAL,
                )
        }
        compose.onNodeWithTag("gameplay-fold-tabletop").assertIsDisplayed()
        compose.onNodeWithTag("gameplay-action-input").performClick()
        compose.waitUntil(10000) { imeBottom > 0 }
        compose.onNodeWithTag("gameplay-action-input").assertIsFocused()
        compose.onNodeWithTag("gameplay-action-input").performTextReplacement("Keep typing after the keyboard opens")
        assertAvoidsFold("gameplay-action-input")
        Espresso.pressBack()
        compose.waitUntil(10000) { imeBottom == 0 }
        compose.onNodeWithTag("gameplay-action-input").assertTextContains("Keep typing after the keyboard opens")
    }

    private fun verticalFold(): WindowFold =
        WindowFold(
            Rect(viewportInWindow.left + 380f, 0f, viewportInWindow.left + 404f, 10000f),
            FoldOrientation.VERTICAL,
        )

    private fun horizontalFold(): WindowFold =
        WindowFold(
            Rect(0f, viewportInWindow.top + 450f, 10000f, viewportInWindow.top + 474f),
            FoldOrientation.HORIZONTAL,
        )

    private fun assertAvoidsFold(tag: String) {
        val bounds = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInWindow
        val cut = fold!!.boundsInWindow
        val safe =
            if (fold!!.orientation ==
                FoldOrientation.VERTICAL
            ) {
                bounds.right <= cut.left || bounds.left >= cut.right
            } else {
                bounds.bottom <= cut.top || bounds.top >= cut.bottom
            }
        assertTrue("$tag overlaps fold: $bounds vs $cut", safe)
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    private fun Screen() {
        // Controlled viewport tests supply their own sizes; only the dedicated native-size test opens the real IME.
        InterceptPlatformTextInput(interceptor = { request, next ->
            if (realWindow) next.startInputMethod(request) else awaitCancellation()
        }) {
            ScreenContent()
        }
    }

    @Composable
    private fun ScreenContent() {
        val actualDensity = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(if (realWindow) actualDensity else 1f, scale)) {
            val ime = WindowInsets.ime.getBottom(LocalDensity.current)
            SideEffect { imeBottom = ime }
            ArcaneConsoleTheme {
                Box(
                    modifier =
                        (
                            if (realWindow) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier.requiredSize(
                                    width.dp,
                                    height.dp,
                                )
                            }
                        ).onGloballyPositioned {
                            val origin = it.positionInWindow()
                            viewportInWindow =
                                Rect(origin.x, origin.y, origin.x + it.size.width, origin.y + it.size.height)
                        },
                ) {
                    KataribeNanoAppRoot(
                        navigationState =
                            KataribeNanoNavigationState(
                                currentScreen = screen,
                                modelReadinessState = ModelReadinessState.READY,
                                hasCreatedCharacter = true,
                            ),
                        modelSetupState = ModelSetupUiState(),
                        characterCreationState = CharacterCreationUiState(),
                        storyState = state,
                        windowFold = fold,
                        languageState = AppLanguageState(AppLanguageSelection.ENGLISH, AppLanguage.ENGLISH),
                        currentCharacter =
                            PlayerCharacter.create(
                                name = "Akira",
                                characterClass = CharacterClass.FIGHTER,
                                stats = CharacterStats(10, 10, 10, 10, 10, 10),
                            ),
                        onNavigate = { screen = it },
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
                        onRetryPendingTurn = { retried++ },
                        onLanguageSelectionChange = {},
                    )
                }
            }
        }
    }
}

private fun pendingWork(
    clock: kotlin.time.TimeSource = kotlin.time.TimeSource.Monotonic,
): dev.picon.mobile.ondevice.kataribenano.ui.model.TurnWork {
    val action =
        dev.picon.mobile.ondevice.kataribenano.story.model
            .PlayerAction(rawInput = "Inspect the floor")
    val prepared =
        dev.picon.mobile.ondevice.kataribenano.ui.model.PreparedStoryTurn(
            StoryUiState(),
            dev.picon.mobile.ondevice.kataribenano.character.model
                .PlayerCharacter(),
            action,
            dev.picon.mobile.ondevice.kataribenano.story.model
                .SceneResolutionResult(action = action),
        )
    return dev.picon.mobile.ondevice.kataribenano.ui.model.TurnWork(
        prepared,
        dev.picon.mobile.ondevice.kataribenano.ui.model.TurnPhase.NARRATING,
        clock.markNow(),
    )
}
