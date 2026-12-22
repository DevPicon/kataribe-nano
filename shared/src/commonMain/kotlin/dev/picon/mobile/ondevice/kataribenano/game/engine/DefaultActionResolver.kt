package dev.picon.mobile.ondevice.kataribenano.game.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.engine.DiceEngine
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceCheck
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.story.engine.VaultDialogueFacts
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.DialogueFact
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import kotlin.math.floor

class DefaultActionResolver(
    private val diceEngine: DiceEngine,
) : ActionResolver {

    override suspend fun resolve(request: SceneResolutionRequest): SceneResolutionResult {
        resolveWithoutDice(request)?.let { return it }
        val action = request.action
        val rule = ruleFor(action, request.character)

        if (rule == null) {
            return SceneResolutionResult(
                scene = request.scene,
                action = action,
                success = true,
                mechanicalSummary = automaticSummary(action),
            )
        }

        val modifier = request.character.modifierFor(rule.stat)
        val check =
            DiceCheck(
                difficultyClass = rule.difficultyClass,
                modifier = modifier,
                reason = "${rule.label} check",
            )
        val checkResult = diceEngine.resolve(check)
        val success =
            requireNotNull(checkResult.success) {
                "Action resolver requires a success value for check-based actions."
            }
        val diceResolution =
            DiceRollResult(
                roll = DiceRoll(diceCount = 1, sides = 20, modifier = modifier),
                dice = listOf(checkResult.dieRoll),
                total = checkResult.total,
            )

        val learnedFact = if (success && action.rawInput.isNotBlank()) authoredDialogueFact(request) else null
        val grantedItem = VaultRoute.keyGrant(learnedFact, request.character)
        return SceneResolutionResult(
            scene = request.scene,
            action = action,
            diceResolution = diceResolution,
            difficultyClass = rule.difficultyClass,
            success = success,
            mechanicalSummary =
                mechanicalSummary(
                    label = rule.label,
                    target = action.target,
                    total = checkResult.total,
                    difficultyClass = rule.difficultyClass,
                    success = success,
                ),
            learnedDialogueFact = learnedFact,
            grantedItem = grantedItem,
            storyEntries =
                listOf(
                    StoryEntry(
                        id = storyEntryId(action),
                        type = StoryEntryType.DICE_RESULT,
                        text = "${rule.label} check ${checkResult.total} vs DC ${rule.difficultyClass}",
                        diceResolution = diceResolution,
                    ),
                ),
        )
    }

    /** Authored routes keep priority over the generic possession check. */
    private fun resolveWithoutDice(request: SceneResolutionRequest): SceneResolutionResult? =
        InventoryRules.answerQuestion(request)
            ?: VaultRoute.resolveGateUse(request)
            ?: NorthWeighstation.resolve(request)
            ?: ArchiveCaravanChoice.resolve(request)
            ?: InventoryRules.resolveUse(request)

    private fun authoredDialogueFact(request: SceneResolutionRequest): DialogueFact? {
        val action = request.action
        val target = action.target
        if (
            request.scene?.id != VaultDialogueFacts.SCENE_ID || action.type != ActionType.TALK ||
            target?.type != ActionTargetType.NPC || target.id != "whispering-custodian"
        ) {
            return null
        }

        return VaultDialogueFacts.forConversation(action.rawInput)
    }

    private fun ruleFor(
        action: PlayerAction,
        character: PlayerCharacter?,
    ): ActionRule? =
        when (action.type) {
            ActionType.ATTACK -> {
                ActionRule(
                    stat = CharacterStat.STRENGTH,
                    difficultyClass = 12,
                    label = "Attack",
                )
            }

            ActionType.INSPECT -> {
                ActionRule(
                    stat = CharacterStat.WISDOM,
                    difficultyClass = 11,
                    label = "Inspect",
                )
            }

            ActionType.TALK -> {
                ActionRule(
                    stat = CharacterStat.CHARISMA,
                    difficultyClass = 10,
                    label = "Talk",
                )
            }

            ActionType.CAST_SPELL -> {
                ActionRule(
                    stat = spellcastingStat(character),
                    difficultyClass = 13,
                    label = "Spell",
                )
            }

            ActionType.SNEAK -> {
                ActionRule(
                    stat = CharacterStat.DEXTERITY,
                    difficultyClass = 14,
                    label = "Sneak",
                )
            }

            ActionType.USE_ITEM,
            ActionType.CUSTOM,
            -> {
                null
            }
        }

    private fun spellcastingStat(character: PlayerCharacter?): CharacterStat =
        when (character?.characterClass) {
            CharacterClass.BARD,
            CharacterClass.PALADIN,
            CharacterClass.SORCERER,
            CharacterClass.WARLOCK,
            -> CharacterStat.CHARISMA

            CharacterClass.CLERIC,
            CharacterClass.DRUID,
            CharacterClass.RANGER,
            -> CharacterStat.WISDOM

            CharacterClass.WIZARD,
            CharacterClass.PSION,
            -> CharacterStat.INTELLIGENCE

            CharacterClass.BARBARIAN,
            CharacterClass.FIGHTER,
            CharacterClass.MONK,
            CharacterClass.ROGUE,
            null,
            -> CharacterStat.INTELLIGENCE
        }

    private fun automaticSummary(action: PlayerAction): String {
        val target = action.target?.displayName?.takeIf { it.isNotBlank() }
        return if (target == null) {
            "${action.type.name.lowercase().replace('_', ' ')} resolves without a dice check."
        } else {
            "${action.type.name.lowercase().replace('_', ' ')} on $target resolves without a dice check."
        }
    }

    private fun mechanicalSummary(
        label: String,
        target: ActionTarget?,
        total: Int,
        difficultyClass: Int,
        success: Boolean,
    ): String {
        val targetText =
            target
                ?.displayName
                ?.takeIf { it.isNotBlank() }
                ?.let { " on $it" }
                .orEmpty()
        val outcome = if (success) "succeeds" else "fails"
        return "$label check$targetText $outcome ($total vs DC $difficultyClass)."
    }

    private fun storyEntryId(action: PlayerAction): String =
        buildString {
            append("dice-")
            append(action.type.name.lowercase())
            action.target?.id?.takeIf { it.isNotBlank() }?.let {
                append("-")
                append(it)
            }
        }

    private fun PlayerCharacter?.modifierFor(stat: CharacterStat): Int {
        val score = this?.stats?.get(stat) ?: return 0
        return floor((score - 10) / 2.0).toInt()
    }

    private data class ActionRule(
        val stat: CharacterStat,
        val difficultyClass: Int,
        val label: String,
    )
}
