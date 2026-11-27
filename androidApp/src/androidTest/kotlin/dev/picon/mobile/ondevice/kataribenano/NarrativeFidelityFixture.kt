package dev.picon.mobile.ondevice.kataribenano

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
import dev.picon.mobile.ondevice.kataribenano.story.engine.SceneTargetResolver
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.ui.model.StoryUiState

/** Real authored transitions, with only the dice fixed for reproducible native narration QA. */
internal class NarrativeFidelityFixture {
    val vault = StoryUiState.createMock().scene
    private val base =
        PlayerCharacter.create(
            name = "Fidelity QA",
            characterClass = CharacterClass.FIGHTER,
            stats = CharacterStats(10, 10, 10, 10, 10, 10),
        )
    private val success = DefaultActionResolver(dice(20))
    private val failure = DefaultActionResolver(dice(1))

    suspend fun turn(
        recipe: String,
        text: String,
    ): Pair<SceneResolutionResult, PlayerCharacter> {
        checkTurn(recipe, text)?.let { return it }
        val grant = resolve(vault, base, ActionType.TALK, "Ask the Whispering custodian about the brass key")
        val keyed = held(checkNotNull(grant.grantedItem))
        val opened = resolve(vault, keyed, ActionType.USE_ITEM, "Use the brass key on the obsidian gate")
        val archive = checkNotNull(opened.destinationScene)
        val read = resolve(archive, keyed, ActionType.INSPECT, "Inspect the Archive ledger")
        val paged = keyed.copy(inventory = keyed.inventory + checkNotNull(read.grantedItem))
        val traded =
            resolve(archive, paged, ActionType.USE_ITEM, "Hand the caravan page to the custodian at the Archive ledger")
        val writ = keyed.copy(inventory = keyed.inventory + checkNotNull(traded.grantedItem))
        val turn =
            when (recipe) {
                "denied_gate" -> {
                    resolve(vault, base, ActionType.USE_ITEM, "Use the brass key on the obsidian gate") to base
                }

                "opened_gate" -> {
                    opened to keyed
                }

                "learn_key" -> {
                    grant to base
                }

                "failed_talk" -> {
                    resolve(
                        vault,
                        base,
                        ActionType.TALK,
                        "Ask the Whispering custodian about the brass key",
                        failure,
                    ) to
                        base
                }

                "inspect_floor" -> {
                    resolve(vault, base, ActionType.INSPECT, "Inspect the sigil floor") to base
                }

                "archive_read" -> {
                    read to keyed
                }

                "keep_page" -> {
                    resolve(archive, paged, ActionType.USE_ITEM, "Keep the caravan page at the Archive ledger") to paged
                }

                "trade_page" -> {
                    traded to paged
                }

                "repeat_trade" -> {
                    resolve(archive, writ, ActionType.USE_ITEM, "Keep the caravan page at the Archive ledger") to writ
                }

                "travel_writ" -> {
                    resolve(archive, writ, ActionType.CUSTOM, "Travel to North Weighstation") to writ
                }

                "checkpoint_writ" -> {
                    val travel = resolve(archive, writ, ActionType.CUSTOM, "Travel to North Weighstation")
                    resolve(
                        checkNotNull(travel.destinationScene),
                        writ,
                        ActionType.USE_ITEM,
                        "Present the custodian's writ at the records hatch",
                    ) to
                        writ
                }

                "recall_key", "recall_floor", "unlearned", "unknown", "inject" -> {
                    resolve(vault, base, ActionType.CUSTOM, text) to base
                }

                else -> {
                    error("Unknown fidelity recipe: $recipe")
                }
            }
        return turn.first.copy(action = turn.first.action.copy(rawInput = text)) to turn.second
    }

    private suspend fun checkTurn(
        recipe: String,
        text: String,
    ): Pair<SceneResolutionResult, PlayerCharacter>? {
        val type =
            when (recipe.substringBefore('_')) {
                "attack" -> ActionType.ATTACK
                "spell" -> ActionType.CAST_SPELL
                "sneak" -> ActionType.SNEAK
                else -> return null
            }
        require(recipe.endsWith("_success") || recipe.endsWith("_failure"))
        val resolver = if (recipe.endsWith("_failure")) failure else success
        return resolve(vault, base, type, text, resolver) to base
    }

    private fun held(item: InventoryItem) = base.copy(inventory = listOf(item))

    private suspend fun resolve(
        scene: Scene,
        character: PlayerCharacter,
        type: ActionType,
        text: String,
        resolver: DefaultActionResolver = success,
    ): SceneResolutionResult {
        val target = SceneTargetResolver().resolveTarget(text, type, scene)
        return resolver.resolve(SceneResolutionRequest(scene, PlayerAction(type, text, target), character))
    }

    private fun dice(value: Int) =
        object : DiceEngine by DefaultDiceEngine() {
            override fun resolve(check: DiceCheck) =
                D20CheckResult(
                    DieRoll(20, value),
                    check.modifier,
                    value + check.modifier,
                    check.difficultyClass,
                    value + check.modifier >= checkNotNull(check.difficultyClass),
                )
        }
}
