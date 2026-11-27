package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DefaultDiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.model.D20CheckResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.game.engine.DefaultActionResolver
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrationException
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.story.engine.SceneTargetResolver
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AuthoredRoutesGroundingTest {
    @Test fun everyAuthoredEngineBranchRemainsRenderableInEveryLanguage() =
        runTest {
            val f = Routes()
            val cases = f.cases()
            assertEquals(AuthoredOutcome.entries.toSet(), cases.map { it.first.authoredOutcome }.toSet())
            for ((result, character) in cases) {
                for (language in AppLanguage.entries) {
                    val context = GroundedNarration(result, character, language, emptyList())
                    val required =
                        Json
                            .parseToJsonElement(context.request)
                            .jsonObject
                            .getValue("required_beats")
                            .jsonArray
                    val refs = required.map { it.jsonPrimitive.content }
                    val plan = """{"version":1,"tone":"direct","beats":""" + required.toString() + "}"
                    val rendered = context.deliver(plan)
                    assertEquals(
                        NarrativeDelivery.MODEL_PLAN,
                        rendered.diagnostics!!.delivery,
                        result.authoredOutcome.toString(),
                    )
                    assertEquals(refs, rendered.diagnostics!!.selectedReferences)
                    assertTrue(rendered.text.isNotBlank())
                }
            }
        }

    @Test fun presentationMetadataCannotClaimAnEffectTheFieldsDoNotAuthorize() {
        val bad = SceneResolutionResult(success = false, authoredOutcome = AuthoredOutcome.GATE_OPEN)
        assertFailsWith<LocalNarrationException> {
            GroundedNarration(bad, null, AppLanguage.ENGLISH, emptyList())
        }
    }

    private class Routes {
        private val base =
            PlayerCharacter.create(
                name = "Route QA",
                characterClass = CharacterClass.FIGHTER,
                stats = CharacterStats(10, 10, 10, 10, 10, 10),
            )
        private val engine =
            DefaultActionResolver(
                object : DiceEngine by DefaultDiceEngine() {
                    override fun resolve(check: DiceCheck) =
                        D20CheckResult(
                            DieRoll(20, 20),
                            check.modifier,
                            20 + check.modifier,
                            check.difficultyClass,
                            true,
                        )
                },
            )
        private val captured = mutableListOf<Pair<SceneResolutionResult, PlayerCharacter>>()

        suspend fun cases(): List<Pair<SceneResolutionResult, PlayerCharacter>> {
            val vault = StoryUiState.createMock().scene
            turn(vault, base, ActionType.USE_ITEM, "Use the brass key on the obsidian gate")
            val key = turn(vault, base, ActionType.TALK, "Ask the Whispering custodian about the brass key")
            val keyed = apply(base, key)
            turn(vault, keyed, ActionType.USE_ITEM, "Use the obsidian gate")
            val opened = turn(vault, keyed, ActionType.USE_ITEM, "Use the brass key on the obsidian gate")
            val archive = checkNotNull(opened.destinationScene)
            turn(archive, keyed, ActionType.USE_ITEM, "Keep the caravan page at the Archive ledger")
            turn(archive, keyed, ActionType.CUSTOM, "Travel to North Weighstation")
            val read = turn(archive, keyed, ActionType.INSPECT, "Inspect the Archive ledger")
            val paged = apply(keyed, read)
            turn(archive, paged, ActionType.USE_ITEM, "Touch the Archive ledger")
            val kept = turn(archive, paged, ActionType.USE_ITEM, "Keep the caravan page at the Archive ledger")
            val traded =
                turn(
                    archive,
                    paged,
                    ActionType.USE_ITEM,
                    "Hand the caravan page to the custodian at the Archive ledger",
                )
            val evidence = apply(paged, kept)
            val writ = apply(paged, traded)
            turn(archive, evidence, ActionType.INSPECT, "Inspect the Archive ledger")
            turn(archive, writ, ActionType.USE_ITEM, "Keep the caravan page at the Archive ledger")
            val travel = turn(archive, evidence, ActionType.CUSTOM, "Travel to North Weighstation")
            turn(archive, writ, ActionType.CUSTOM, "Travel to North Weighstation")
            checkpoint(checkNotNull(travel.destinationScene), keyed, evidence, writ)
            return captured.filter { it.first.authoredOutcome != null }
        }

        private suspend fun checkpoint(
            scene: Scene,
            keyed: PlayerCharacter,
            evidence: PlayerCharacter,
            writ: PlayerCharacter,
        ) {
            for (actor in listOf(
                keyed,
                evidence,
                writ,
            )) {
                turn(scene, actor, ActionType.INSPECT, "Inspect the records hatch")
            }
            turn(scene, keyed, ActionType.USE_ITEM, "Use the records hatch")
            turn(scene, evidence, ActionType.USE_ITEM, "Show the caravan evidence to the weighmaster")
            turn(scene, writ, ActionType.USE_ITEM, "Present the custodian's writ at the records hatch")
        }

        private suspend fun turn(
            scene: Scene,
            actor: PlayerCharacter,
            type: ActionType,
            text: String,
        ): SceneResolutionResult {
            val target = SceneTargetResolver().resolveTarget(text, type, scene)
            val result =
                engine.resolve(
                    SceneResolutionRequest(
                        scene,
                        dev.picon.mobile.ondevice.kataribenano.story.model
                            .PlayerAction(type, text, target),
                        actor,
                    ),
                )
            captured += result to actor
            return result
        }

        private fun apply(
            actor: PlayerCharacter,
            result: SceneResolutionResult,
        ) = actor.copy(
            inventory =
                actor.inventory.filterNot { it.id == result.consumedItemId } +
                    listOfNotNull(
                        result.grantedItem,
                    ),
        )
    }
}
