package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.game.engine.ActionResolver
import dev.picon.mobile.ondevice.kataribenano.game.engine.VaultRoute
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapAdmissionFilter
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapEntry
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapState
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrationException
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import dev.picon.mobile.ondevice.kataribenano.story.engine.SceneTargetResolver
import dev.picon.mobile.ondevice.kataribenano.story.engine.TargetResolver
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.CONFIRMED_CLUE_ENTRY_PREFIX
import dev.picon.mobile.ondevice.kataribenano.story.model.DialogueFact
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType

data class StoryUiState(
    val scene: Scene = defaultStoryScene(),
    val storyLog: List<StoryEntry> = defaultStoryLog(defaultStoryScene()),
    val selectedActionType: ActionType = ActionType.CUSTOM,
    val actionInput: String = "",
    val latestResolution: SceneResolutionResult? = null,
    val latestPrompt: String = "",
    val lastRetrievedLore: List<RetrievedMemory> = emptyList(),
    val validationMessage: String? = null,
    val turnWork: TurnWork? = null,
    val recapState: RecapState = RecapState(),
) {
    internal val storyAnchorIndex: Int
        get() {
            var anchor = storyLog.indexOfLast { it.type == StoryEntryType.NARRATION }.coerceAtLeast(0)
            while (storyLog.getOrNull(anchor - 1)?.type == StoryEntryType.SYSTEM_PROMPT) {
                anchor--
            }
            return anchor
        }

    val pendingAction: PlayerAction?
        get() =
            actionInput
                .trim()
                .takeIf { it.isNotBlank() }
                ?.let { rawInput ->
                    PlayerAction.create(
                        type = selectedActionType,
                        rawInput = rawInput,
                    )
                }

    val isGeneratingNarration: Boolean
        get() = turnWork?.phase == TurnPhase.NARRATING

    val canChangeModel: Boolean
        get() = turnWork == null || turnWork.phase == TurnPhase.NARRATION_FAILED

    val canSubmitAction: Boolean
        get() = pendingAction != null && turnWork == null

    fun withActionInput(rawInput: String): StoryUiState =
        copy(
            actionInput = rawInput,
            validationMessage = null,
        )

    fun withSelectedActionType(actionType: ActionType): StoryUiState =
        copy(
            selectedActionType = actionType,
            validationMessage = null,
        )

    suspend fun prepareTurn(
        character: PlayerCharacter,
        actionResolver: ActionResolver,
        targetResolver: TargetResolver = SceneTargetResolver(),
    ): PreparedStoryTurn? {
        val resolvedAction = pendingAction ?: return null
        val playerCharacter = character
        // Attach a target from the scene when the player's input names a known entity.
        val actionWithTarget =
            if (resolvedAction.target == null) {
                val target = targetResolver.resolveTarget(resolvedAction.rawInput, resolvedAction.type, scene)
                if (target != null) resolvedAction.copy(target = target) else resolvedAction
            } else {
                resolvedAction
            }

        val resolution =
            actionResolver.resolve(
                SceneResolutionRequest(
                    scene = scene,
                    action = actionWithTarget,
                    character = playerCharacter,
                    recentEntries = storyLog.takeLast(6),
                ),
            )

        return PreparedStoryTurn(this, playerCharacter, resolvedAction, resolution)
    }

    suspend fun submitAction(
        character: PlayerCharacter?,
        actionResolver: ActionResolver,
        narrationOrchestrator: NarrationOrchestrator,
        targetResolver: TargetResolver = SceneTargetResolver(),
    ): StoryUiState {
        if (turnWork != null) return this
        val validation =
            when {
                pendingAction == null -> "Enter an action before resolving the scene."
                character == null -> "Create a character before entering story gameplay."
                else -> null
            }
        if (validation != null) return copy(validationMessage = validation)
        val prepared = checkNotNull(prepareTurn(checkNotNull(character), actionResolver, targetResolver))
        val narration =
            try {
                narrationOrchestrator.narrateIfAvailable(
                    prepared.resolution,
                    character,
                    recapState.toRecapString(),
                ) ?: return this
            } catch (exception: LocalNarrationException) {
                return copy(latestResolution = prepared.resolution, validationMessage = exception.message)
            }
        return copy(actionInput = "").appendNarration(prepared, narration)
    }

    /** Merge into the current draft; the submitted turn always uses its frozen history. */
    fun appendNarration(
        prepared: PreparedStoryTurn,
        narration: NarrationOutput,
        confirmedClue: DialogueFact? = prepared.resolution.learnedDialogueFact,
    ): StoryUiState {
        val resolution = prepared.resolution
        val resolvedAction = prepared.action
        val storyLog = prepared.base.storyLog
        val recapState = prepared.base.recapState
        val resultingScene = resolution.destinationScene ?: prepared.base.scene
        val clueFeedback = confirmedClueFeedback(confirmedClue, resolution, storyLog)
        val itemFeedback =
            resolution.grantedItem?.let {
                StoryEntry(
                    id = "item-received-${it.id}",
                    type = StoryEntryType.SYSTEM_PROMPT,
                    text = "Item received: ${it.name}.",
                )
            }
        val updatedLog =
            storyLog +
                StoryEntry(
                    id = "action-${storyLog.size}",
                    type = StoryEntryType.PLAYER_ACTION,
                    text = resolvedAction.rawInput,
                    action = resolvedAction,
                ) +
                resolution.storyEntries +
                listOfNotNull(clueFeedback, itemFeedback) +
                StoryEntry(
                    id = "narration-${storyLog.size + resolution.storyEntries.size + 1}",
                    type = StoryEntryType.NARRATION,
                    text = narration.text,
                )

        val turnNumber = storyLog.size
        val updatedRecapState =
            if (RecapAdmissionFilter.shouldAdmit(resolution)) {
                val recapEntry =
                    RecapEntry(
                        id = "turn-recap-$turnNumber",
                        summary = buildTurnSummary(resolution),
                        importance = if (resolution.success) 0.5f else 0.4f,
                        sourceSceneId = scene.id,
                        sourceTurn = turnNumber,
                        createdAtTurn = turnNumber,
                    )
                recapState.withEntry(recapEntry).copy(currentSceneId = resultingScene.id)
            } else {
                recapState.copy(currentSceneId = resultingScene.id)
            }

        return copy(
            scene = resultingScene,
            storyLog = updatedLog,
            latestResolution = resolution,
            latestPrompt = narration.prompt,
            lastRetrievedLore = narration.retrievedLore,
            validationMessage = null,
            recapState = updatedRecapState,
        )
    }

    private fun confirmedClueFeedback(
        clue: DialogueFact?,
        resolution: SceneResolutionResult,
        storyLog: List<StoryEntry>,
    ): StoryEntry? {
        if (clue == null) return null
        val id = CONFIRMED_CLUE_ENTRY_PREFIX + clue.id
        val isAcquisition = resolution.learnedDialogueFact != null
        val justShown =
            storyLog
                .asReversed()
                .drop(1)
                .takeWhile { it.type == StoryEntryType.SYSTEM_PROMPT }
                .any { it.id == id }
        if (justShown || (isAcquisition && storyLog.any { it.id == id })) return null

        return StoryEntry(
            id = id,
            type = StoryEntryType.SYSTEM_PROMPT,
            text = "Confirmed clue: ${clue.statement}",
        )
    }

    private fun buildTurnSummary(resolution: SceneResolutionResult): String {
        val target = resolution.action.target?.displayName
        return when (resolution.action.type) {
            ActionType.ATTACK -> {
                val subject = target ?: "the adversary"
                if (resolution.success) {
                    "Attack check succeeded against $subject"
                } else {
                    "Attack check failed against $subject"
                }
            }

            ActionType.INSPECT -> {
                val subject = target ?: "the area"
                "Examined $subject"
            }

            ActionType.TALK -> {
                val subject = target ?: "an NPC"
                resolution.grantedItem?.let { "Received ${it.name} from $subject" } ?: "Spoke with $subject"
            }

            ActionType.USE_ITEM -> {
                buildUseItemSummary(resolution, target)
            }

            ActionType.CAST_SPELL -> {
                if (resolution.success) "Cast a spell" else "Failed to cast the spell"
            }

            ActionType.SNEAK -> {
                if (resolution.success) "Moved stealthily" else "Failed to sneak"
            }

            ActionType.CUSTOM -> {
                buildCustomSummary(resolution)
            }
        }
    }

    private fun buildCustomSummary(resolution: SceneResolutionResult): String =
        resolution.destinationScene?.let { "Entered ${it.title}" }
            ?: resolution.grantedItem?.let { "Received ${it.name}" }
            ?: resolution.learnedDialogueFact?.statement
            ?: resolution.consumedItemId?.let { "Consumed item $it" }
            ?: "Custom check ${if (resolution.success) "succeeded" else "failed"}; no other event recorded."

    private fun buildUseItemSummary(
        resolution: SceneResolutionResult,
        target: String?,
    ): String {
        val subject = target ?: "an item"
        return resolution.destinationScene?.let { "Entered ${it.title}" }
            ?: if (resolution.success) "Used $subject" else "Failed to use $subject"
    }

    companion object {
        fun createMock(scene: Scene = defaultStoryScene()): StoryUiState =
            StoryUiState(
                scene = scene,
                storyLog = defaultStoryLog(scene),
            )

        /**
         * Restores story UI state from a persisted [GameSnapshot].
         * Uses the snapshot's [GameSnapshot.recapState] for prompt continuity.
         * Falls back to the default scene and log if the snapshot has no story data.
         */
        fun fromSnapshot(snapshot: GameSnapshot): StoryUiState {
            val scene = snapshot.currentScene ?: defaultStoryScene()
            return StoryUiState(
                scene = scene,
                storyLog = snapshot.storyLog.ifEmpty { defaultStoryLog(scene) },
                recapState = snapshot.recapState,
            )
        }
    }
}

private fun defaultStoryScene(): Scene =
    Scene.create(
        id = "vault-antechamber",
        title = "Vault Antechamber",
        description =
            "A damp archive chamber opens around a sealed obsidian gate, " +
                "a whispering custodian, and sigils that flare when touched.",
        availableActions = ActionType.entries,
        suggestedTargets =
            listOf(
                ActionTarget(
                    type = ActionTargetType.OBJECT,
                    id = VaultRoute.GATE_ID,
                    displayName = "Obsidian gate",
                ),
                ActionTarget(
                    type = ActionTargetType.NPC,
                    id = "whispering-custodian",
                    displayName = "Whispering custodian",
                ),
                ActionTarget(
                    type = ActionTargetType.PLACE,
                    id = "sigil-floor",
                    displayName = "Sigil floor",
                ),
            ),
    )

private fun defaultStoryLog(scene: Scene): List<StoryEntry> =
    listOf(
        StoryEntry(
            id = "scene-0",
            type = StoryEntryType.NARRATION,
            text = scene.description,
        ),
        StoryEntry(
            id = "scene-1",
            type = StoryEntryType.SYSTEM_PROMPT,
            text =
                if (scene.id == "vault-antechamber") {
                    "Try Talk: Ask the Whispering custodian about the brass key."
                } else {
                    "Declare your next action."
                },
        ),
    )
