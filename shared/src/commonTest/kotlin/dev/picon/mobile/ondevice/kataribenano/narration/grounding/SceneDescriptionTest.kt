package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.game.engine.DefaultActionResolver
import dev.picon.mobile.ondevice.kataribenano.memory.engine.RetrievalEngine
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrator
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationInput
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.story.engine.SceneTargetResolver
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SceneDescriptionTest {
    private val vault = StoryUiState.createMock().scene
    private val bard =
        PlayerCharacter.create(
            name = "Scene QA",
            characterClass = CharacterClass.BARD,
            stats = CharacterStats(10, 10, 10, 10, 10, 10),
        )
    private val keyed = bard.copy(inventory = listOf(InventoryItem("brass-key", "Brass key", "Opens the gate.")))
    private val fact = RetrievedMemory(MemoryEntry("fact", "The runes flare when touched."), 1f)

    @Test fun ordinaryTurnsNeverOfferTheDescription() =
        runTest {
            val turns =
                listOf(
                    ActionType.CUSTOM to "Who built this vault?",
                    ActionType.CUSTOM to "Could my lute help here?",
                    ActionType.CUSTOM to "Look around for a hidden lever",
                    ActionType.CUSTOM to "Look at the obsidian gate",
                    ActionType.CUSTOM to "What am I carrying?",
                    ActionType.INSPECT to "Inspect the obsidian gate",
                    ActionType.INSPECT to "Inspect the sigil floor",
                    ActionType.TALK to "Ask the custodian about the room",
                    ActionType.ATTACK to "Attack the custodian",
                    ActionType.SNEAK to "Sneak past the custodian",
                    ActionType.USE_ITEM to "Play my lute",
                    ActionType.USE_ITEM to "Use the brass key on the obsidian gate",
                )
            for ((type, text) in turns) {
                val narration = narration(turn(type, text), listOf(fact))
                assertFalse("s0" in narration.meanings(), text)
                assertFalse("\"s0\"" in narration.responseSchema, text)
                val forced = narration.deliver(plan(narration.required() + "s0"))
                assertEquals(listOf("unknown_reference"), forced.diagnostics!!.issues, text)
                assertFalse(vault.description in forced.text, text)
            }
        }

    @Test fun lookingAroundIsAnsweredByTheDescription() =
        runTest {
            val requests =
                listOf(
                    "Look around",
                    "I look around.",
                    "Take a look around me",
                    "Look around the room",
                    "Where am I?",
                    "What do I see?",
                    "What's around me?",
                    "What’s around me?",
                    "Describe this place",
                    "Inspect the area",
                    "What does this place look like?",
                    "Inspect the Vault Antechamber",
                )
            for (text in requests) {
                val narration = narration(turn(ActionType.CUSTOM, text), listOf(fact))
                assertEquals(listOf("s0"), narration.required(), text)
                assertFalse("u0" in narration.meanings(), text)
                val delivered = narration.deliver(plan(listOf("s0")))
                assertEquals(NarrativeDelivery.MODEL_PLAN, delivered.diagnostics!!.delivery, text)
                assertEquals(vault.description, delivered.text, text)
                assertContains(narration.deliver("not a plan").text, vault.description)
            }
        }

    @Test fun anInspectCheckKeepsItsResultWhenLookingAround() =
        runTest {
            for ((die, outcome) in mapOf(20 to "succeeds.", 1 to "does not succeed.")) {
                val result = turn(ActionType.INSPECT, "Look around", die = die)
                assertEquals(die == 20, result.success)
                val narration = narration(result)
                assertEquals(listOf("o0", "s0"), narration.required())
                assertEquals(
                    "Your examination $outcome ${vault.description}",
                    narration.deliver(plan(listOf("o0", "s0"))).text,
                )
            }
        }

    @Test fun anArrivalMayDescribeTheDestinationAndKeepsItsOutcome() =
        runTest {
            val opened = turn(ActionType.USE_ITEM, "Use the brass key on the obsidian gate", keyed)
            val archive = checkNotNull(opened.destinationScene)
            assertEquals(AuthoredOutcome.GATE_OPEN, opened.authoredOutcome)
            val narration = narration(opened)
            assertEquals(listOf("o0"), narration.required())
            assertEquals(
                archive.description,
                narration
                    .meanings()
                    .getValue("s0")
                    .jsonPrimitive.content,
            )
            for (beats in listOf(listOf("o0"), listOf("o0", "s0"))) {
                val delivered = narration.deliver(plan(beats))
                assertEquals(NarrativeDelivery.MODEL_PLAN, delivered.diagnostics!!.delivery)
                assertContains(
                    delivered.text,
                    AuthoredNarrationCatalog.text(AuthoredOutcome.GATE_OPEN, AppLanguage.ENGLISH),
                )
                assertEquals("s0" in beats, archive.description in delivered.text)
            }

            // The next turn in the new scene is ordinary again.
            assertFalse("s0" in narration(turn(ActionType.CUSTOM, "Who wrote this?", scene = archive)).meanings())
        }

    @Test fun thePromptMentionsTheReferenceOnlyOnArrival() =
        runTest {
            val arrival = prompt(turn(ActionType.USE_ITEM, "Use the brass key on the obsidian gate", keyed))
            assertContains(arrival, "Optionally add s0")
            assertFalse("s0" in prompt(turn(ActionType.CUSTOM, "Who built this vault?")))
            val look = prompt(turn(ActionType.CUSTOM, "Look around"))
            assertFalse("Optionally add s0" in look)
            assertTrue("s0" in look)
        }

    private suspend fun prompt(result: SceneResolutionResult): String {
        val narrator =
            object : LocalNarrator {
                override suspend fun narrate(input: NarrationInput) = NarrationOutput(text = "{}")
            }
        val retrieval =
            object : RetrievalEngine {
                override suspend fun retrieve(query: MemoryQuery) = emptyList<RetrievedMemory>()
            }
        return NarrationOrchestrator(narrator, retrieval).narrate(result, bard).prompt
    }

    private fun narration(
        result: SceneResolutionResult,
        lore: List<RetrievedMemory> = emptyList(),
    ) = GroundedNarration(result, bard, AppLanguage.ENGLISH, lore)

    private fun GroundedNarration.json(): JsonObject = Json.parseToJsonElement(request).jsonObject

    private fun GroundedNarration.meanings(): JsonObject = json().getValue("reference_meanings").jsonObject

    private fun GroundedNarration.required(): List<String> =
        json().getValue("required_beats").jsonArray.map { it.jsonPrimitive.content }

    private fun plan(beats: List<String>) =
        """{"version":1,"tone":"direct","beats":[""" + beats.joinToString(",") { "\"$it\"" } + "]}"

    private suspend fun turn(
        type: ActionType,
        text: String,
        character: PlayerCharacter = bard,
        scene: Scene = vault,
        die: Int = 20,
    ): SceneResolutionResult {
        val dice =
            object : DiceEngine by DefaultDiceEngine() {
                override fun resolve(check: DiceCheck) =
                    D20CheckResult(DieRoll(20, die), check.modifier, die, check.difficultyClass, die == 20)
            }
        val action = PlayerAction(type, text, SceneTargetResolver().resolveTarget(text, type, scene))
        return DefaultActionResolver(dice).resolve(SceneResolutionRequest(scene, action, character))
    }
}
