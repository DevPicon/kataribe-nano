package dev.picon.mobile.ondevice.kataribenano.game.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.story.engine.VaultDialogueFacts
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome
import dev.picon.mobile.ondevice.kataribenano.story.model.DialogueFact
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType

/** The authored, deterministic way into the Inner Archive. */
internal object VaultRoute {
    const val GATE_ID = "obsidian-gate"
    private const val KEY_ID = "brass-key"
    private val brassKey =
        InventoryItem(
            id = KEY_ID,
            name = "Brass key",
            description = "The key handed over by the Whispering custodian.",
        )
    val items = listOf(brassKey)
    private val keyUse =
        Regex(
            """(?:use (?:the )?brass[\s-]+key on (?:the )?obsidian gate|""" +
                """(?:open|unlock) (?:the )?obsidian gate with (?:the )?brass[\s-]+key)[.!?]?""",
            RegexOption.IGNORE_CASE,
        )
    private val innerArchive =
        Scene.create(
            id = ArchiveCaravanChoice.SCENE_ID,
            title = "Inner Archive",
            description = "Beyond the obsidian gate, an open ledger rests on a stone reading desk among quiet shelves.",
            availableActions = ActionType.entries,
            suggestedTargets =
                listOf(ActionTarget(ActionTargetType.OBJECT, ArchiveCaravanChoice.LEDGER_ID, "Archive ledger")),
        )

    fun keyGrant(
        fact: DialogueFact?,
        character: PlayerCharacter?,
    ): InventoryItem? =
        brassKey.takeIf { fact?.id == VaultDialogueFacts.BRASS_KEY_FACT_ID && character?.hasBrassKey() == false }

    fun resolveGateUse(request: SceneResolutionRequest): SceneResolutionResult? {
        val action = request.action
        if (request.scene?.id != VaultDialogueFacts.SCENE_ID || action.type != ActionType.USE_ITEM ||
            action.target?.type != ActionTargetType.OBJECT || action.target.id != GATE_ID
        ) {
            return null
        }

        val hasKey = request.character?.hasBrassKey() == true
        val useBrassKey = keyUse.matches(action.rawInput.trim())
        val destination = innerArchive.takeIf { hasKey && useBrassKey }
        val summary =
            when {
                !hasKey -> {
                    "The obsidian gate remains sealed. Ask the Whispering custodian about the brass key."
                }

                !useBrassKey -> {
                    "The gate stays sealed. Choose Use Item and use the brass key on the obsidian gate."
                }

                else -> {
                    "The brass key opens the obsidian gate. You enter the Inner Archive and keep the key. " +
                        "A ledger rests on the reading desk."
                }
            }

        return SceneResolutionResult(
            scene = request.scene,
            action = action,
            success = destination != null,
            mechanicalSummary = summary,
            storyEntries = listOf(feedback("vault-gate", summary)),
            destinationScene = destination,
            authoredOutcome =
                when {
                    !hasKey -> AuthoredOutcome.GATE_MISSING_KEY
                    !useBrassKey -> AuthoredOutcome.GATE_WRONG_USE
                    else -> AuthoredOutcome.GATE_OPEN
                },
        )
    }

    private fun feedback(
        id: String,
        text: String,
    ): StoryEntry = StoryEntry(id = id, type = StoryEntryType.SYSTEM_PROMPT, text = text)

    private fun PlayerCharacter.hasBrassKey(): Boolean = inventory.any { it.id == KEY_ID }
}
