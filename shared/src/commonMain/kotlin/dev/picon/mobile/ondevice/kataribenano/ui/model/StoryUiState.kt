package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.game.engine.ActionResolver
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapAdmissionFilter
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapEntry
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapState
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrationException
import dev.picon.mobile.ondevice.kataribenano.narration.engine.NarrationOrchestrator
import dev.picon.mobile.ondevice.kataribenano.story.engine.SceneTargetResolver
import dev.picon.mobile.ondevice.kataribenano.story.engine.TargetResolver
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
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
    val isGeneratingNarration: Boolean = false,
    val recapState: RecapState = RecapState(),
) {
    val pendingAction: PlayerAction?
        get() = actionInput.trim()
            .takeIf { it.isNotBlank() }
            ?.let { rawInput ->
                PlayerAction.create(
                    type = selectedActionType,
                    rawInput = rawInput,
                )
            }

    val canSubmitAction: Boolean
        get() = pendingAction != null && !isGeneratingNarration

    fun withActionInput(rawInput: String): StoryUiState = copy(
        actionInput = rawInput,
        validationMessage = null,
    )

    fun withSelectedActionType(actionType: ActionType): StoryUiState =
        copy(
            selectedActionType = actionType,
            validationMessage = null,
        )

    suspend fun submitAction(
        character: PlayerCharacter?,
        actionResolver: ActionResolver,
        narrationOrchestrator: NarrationOrchestrator,
        targetResolver: TargetResolver = SceneTargetResolver(),
    ): StoryUiState {
        val resolvedAction =
            pendingAction
                ?: return copy(validationMessage = "Enter an action before resolving the scene.")
        val playerCharacter =
            character
                ?: return copy(validationMessage = "Create a character before entering story gameplay.")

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

        // Use current recapState for this turn's prompt; new entry is added after narration.
        val recap = recapState.toRecapString()

        val narration =
            try {
                narrationOrchestrator.narrateIfAvailable(
                    resolution = resolution,
                    character = playerCharacter,
                    recap = recap,
                ) ?: return this
            } catch (exception: LocalNarrationException) {
                return copy(
                    latestResolution = resolution,
                    validationMessage = exception.message ?: "Local narration is unavailable.",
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
                recapState.withEntry(recapEntry).copy(currentSceneId = scene.id)
            } else {
                recapState.copy(currentSceneId = scene.id)
            }

        return copy(
            storyLog = updatedLog,
            latestResolution = resolution,
            latestPrompt = narration.prompt,
            lastRetrievedLore = narration.retrievedLore,
            actionInput = "",
            validationMessage = null,
            recapState = updatedRecapState,
        )
    }

    private fun buildTurnSummary(resolution: SceneResolutionResult): String {
        val target = resolution.action.target?.displayName
        return when (resolution.action.type) {
            ActionType.ATTACK -> {
                val subject = target ?: "the adversary"
                if (resolution.success) "Attacked $subject" else "Failed to defeat $subject"
            }

            ActionType.INSPECT -> {
                val subject = target ?: "the area"
                "Examined $subject"
            }

            ActionType.TALK -> {
                val subject = target ?: "an NPC"
                "Spoke with $subject"
            }

            ActionType.USE_ITEM -> {
                val subject = target ?: "an item"
                if (resolution.success) "Used $subject" else "Failed to use $subject"
            }

            ActionType.CAST_SPELL -> {
                if (resolution.success) "Cast a spell" else "Failed to cast the spell"
            }

            ActionType.SNEAK -> {
                if (resolution.success) "Moved stealthily" else "Failed to sneak"
            }

            ActionType.CUSTOM -> {
                resolution.action.rawInput
                    .take(50)
                    .trimEnd()
            }
        }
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
                    id = "obsidian-gate",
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
            text = "Declare your next action in the antechamber.",
        ),
    )
