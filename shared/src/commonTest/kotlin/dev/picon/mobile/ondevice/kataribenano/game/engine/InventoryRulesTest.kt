package dev.picon.mobile.ondevice.kataribenano.game.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterLoadout
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.character.model.StartingItems
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapAdmissionFilter
import dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicMemoryExtractionEngine
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryExtractionRequest
import dev.picon.mobile.ondevice.kataribenano.narration.grounding.GroundedNarration
import dev.picon.mobile.ondevice.kataribenano.narration.grounding.NarrativeDelivery
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.story.engine.SceneTargetResolver
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InventoryRulesTest {
    private val vault = StoryUiState.createMock().scene
    private val brassKey = InventoryItem("brass-key", "Brass key", "Opens the gate.")
    private val bard =
        PlayerCharacter.create(
            name = "Inventory QA",
            characterClass = CharacterClass.BARD,
            stats = CharacterStats(10, 10, 10, 10, 10, 10),
        )
    private val noDice =
        object : DiceEngine by DefaultDiceEngine() {
            override fun resolve(check: DiceCheck): D20CheckResult = error("Inventory must not roll dice.")
        }

    @Test fun everyStartingItemHasAnAuthoredName() {
        for (loadout in CharacterLoadout.allPresets().values) {
            val items = StartingItems.of(loadout)
            assertEquals(loadout.inventoryItemIds.size + 1, items.size)
            for (id in loadout.inventoryItemIds) assertTrue(id in StartingItems.all.map { it.id })
        }
        assertEquals("Thieves' tools", StartingItems.kitItem("thieves-tools").name)
        assertEquals("Old relic", StartingItems.kitItem("old-relic").name)
    }

    @Test fun carriedItemsJoinWeaponKitAndAcquiredItems() {
        val names = bard.copy(inventory = listOf(brassKey)).carriedItems.map { it.name }
        assertEquals(listOf("Rapier", "Lute", "Travel journal", "Brass key"), names)
        assertTrue(bard.inventory.isEmpty())
        assertTrue(PlayerCharacter().carriedItems.isEmpty())
    }

    @Test fun usingWhatIsNotHeldOrHasNoEffectNeverBecomesAnEvent() =
        runTest {
            val cases =
                mapOf(
                    "Use the thieves' tools" to "You are not carrying this item: Thieves' tools. Nothing happens.",
                    "Use the brass key" to "You are not carrying this item: Brass key. Nothing happens.",
                    "Play my lute" to "You carry this item: Lute. Using it that way has no effect here.",
                    "Use the journal" to "You carry this item: Travel journal. Using it that way has no effect here.",
                    "Use the dragon orb on the sigil floor" to
                        "Name an item you carry. You carry: Rapier, Lute, Travel journal.",
                )
            for ((text, summary) in cases) {
                val result = turn(ActionType.USE_ITEM, text)
                assertFalse(result.success, text)
                assertEquals(summary, result.mechanicalSummary)
                assertNoEvent(result)
                assertContains(narrate(result, bard), summary)
            }
        }

    @Test fun aConsumedItemIsNoLongerUsable() =
        runTest {
            val page = InventoryItem("caravan-page", "Caravan page")
            val holding = turn(ActionType.USE_ITEM, "Use the caravan page", bard.copy(inventory = listOf(page)))
            assertContains(holding.mechanicalSummary, "You carry this item")
            assertContains(turn(ActionType.USE_ITEM, "Use the caravan page").mechanicalSummary, "You are not carrying")
        }

    @Test fun aShortNameMeansACarriedItemButNotADifferentOne() =
        runTest {
            val keyed = bard.copy(inventory = listOf(brassKey))
            assertContains(turn(ActionType.USE_ITEM, "Use the key", keyed).mechanicalSummary, "Brass key. Using")
            assertContains(turn(ActionType.USE_ITEM, "Use the silver key", keyed).mechanicalSummary, "Name an item")
            // The player has not named the brass key in full, so its existence is not revealed.
            assertFalse("Brass" in turn(ActionType.USE_ITEM, "Use the key").mechanicalSummary)
        }

    @Test fun authoredRoutesKeepPriority() =
        runTest {
            val text = "Use the brass key on the obsidian gate"
            assertEquals(AuthoredOutcome.GATE_MISSING_KEY, turn(ActionType.USE_ITEM, text).authoredOutcome)
            val opened = turn(ActionType.USE_ITEM, text, bard.copy(inventory = listOf(brassKey)))
            assertEquals(AuthoredOutcome.GATE_OPEN, opened.authoredOutcome)
        }

    @Test fun inventoryQuestionsAreAnsweredFromTheCurrentList() =
        runTest {
            val keyed = bard.copy(inventory = listOf(brassKey))
            val list = "You carry: Rapier, Lute, Travel journal, Brass key."
            val cases =
                mapOf(
                    "What am I carrying?" to list,
                    "What do I have?" to list,
                    "What's in my bag?" to list,
                    "What is in my inventory?" to list,
                    "Check my inventory" to list,
                    "Do I still have the brass key for the obsidian gate?" to "Yes. You carry this item: Brass key.",
                    "Am I carrying the thieves' tools?" to "No. You are not carrying this item: Thieves' tools.",
                )
            for ((text, answer) in cases) {
                for (type in listOf(ActionType.CUSTOM, ActionType.INSPECT, ActionType.USE_ITEM)) {
                    val result = turn(type, text, keyed)
                    assertEquals(answer, result.mechanicalSummary, "$type $text")
                    assertNoEvent(result)
                    assertContains(narrate(result, keyed), answer)
                }
            }
        }

    @Test fun otherQuestionsStayNormalTurns() {
        for (text in listOf("Do I have a chance?", "What do I have to do?", "Inspect the obsidian gate")) {
            assertNull(InventoryRules.answerQuestion(request(ActionType.CUSTOM, text, bard)), text)
        }
    }

    @Test fun aMentionedCarriedItemIsOfferedToTheNarrator() =
        runTest {
            val result = turn(ActionType.CUSTOM, "Could my lute help here?")
            val narration = GroundedNarration(result, bard, AppLanguage.ENGLISH, emptyList())
            assertContains(narration.request, "You carry: Lute.")
            assertTrue("""["i0","u0"]""" in narration.responseSchema)
            val delivered = narration.deliver("""{"version":1,"tone":"direct","beats":["i0","u0"]}""")
            assertEquals(NarrativeDelivery.MODEL_PLAN, delivered.diagnostics?.delivery)
            assertEquals("You carry: Lute. You have no confirmed answer to that request.", delivered.text)

            val unrelated = turn(ActionType.CUSTOM, "Could my rope help here?")
            assertFalse("i0" in GroundedNarration(unrelated, bard, AppLanguage.ENGLISH, emptyList()).request)
        }

    private fun assertNoEvent(result: SceneResolutionResult) {
        assertNull(result.diceResolution)
        assertNull(result.grantedItem)
        assertNull(result.consumedItemId)
        assertNull(result.destinationScene)
        assertFalse(RecapAdmissionFilter.shouldAdmit(result))
        assertTrue(DeterministicMemoryExtractionEngine().extract(MemoryExtractionRequest(result)).isEmpty())
    }

    private fun narrate(
        result: SceneResolutionResult,
        character: PlayerCharacter,
    ): String =
        GroundedNarration(result, character, AppLanguage.ENGLISH, emptyList())
            .deliver("""{"version":1,"tone":"direct","beats":["o0"]}""")
            .text

    private suspend fun turn(
        type: ActionType,
        text: String,
        character: PlayerCharacter = bard,
    ): SceneResolutionResult = DefaultActionResolver(noDice).resolve(request(type, text, character))

    private fun request(
        type: ActionType,
        text: String,
        character: PlayerCharacter,
    ) = SceneResolutionRequest(
        vault,
        PlayerAction(type, text, SceneTargetResolver().resolveTarget(text, type, vault)),
        character,
    )
}
