package dev.picon.mobile.ondevice.kataribenano.game.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType

internal object NorthWeighstation {
    const val TRAVEL_HINT = "Choose Custom and enter ‘Travel to North Weighstation’ to follow the lead."
    private const val TRAVEL = "travel to north weighstation"
    private const val EVIDENCE = "show the caravan evidence to the weighmaster"
    private const val WRIT = "present the custodian's writ at the records hatch"
    private val checkpoint =
        Scene.create(
            id = "north-weighstation",
            title = "North Weighstation",
            description = "A weighmaster watches the yard while a records clerk tends the shuttered hatch.",
            availableActions = ActionType.entries,
            suggestedTargets =
                listOf(
                    ActionTarget(ActionTargetType.NPC, "weighmaster", "Weighmaster"),
                    ActionTarget(ActionTargetType.OBJECT, "records-hatch", "Records hatch"),
                ),
        )
    private val riverFork =
        Scene.create(
            id = "river-fork",
            title = "River Fork",
            description = "The road ends at a fork in the river. The caravan's trail continues beyond the checkpoint.",
            availableActions = ActionType.entries,
        )
    private val routes =
        mapOf(
            EVIDENCE to
                Route(
                    ArchiveCaravanChoice.EVIDENCE_ID,
                    "Use Item: ‘Show the caravan evidence to the weighmaster’.",
                    InventoryItem(
                        "ford-directions",
                        "Ford directions",
                        "At River Fork, look for a broken-wheel mark on the river stones to find the hidden ford.",
                    ),
                    "The weighmaster recognizes the original and guides you along the yard path to River Fork.",
                ),
            WRIT to
                Route(
                    ArchiveCaravanChoice.WRIT_ID,
                    "Use Item: ‘Present the custodian's writ at the records hatch’.",
                    InventoryItem(
                        "ferry-counterseal",
                        "Ferry counterseal",
                        "At River Fork, show the counterseal to the west-bank ferryman to claim a crossing.",
                    ),
                    "The clerk verifies the writ and lets you take the official towpath to River Fork.",
                ),
        )
    val items = routes.values.map { it.reward }

    fun resolve(request: SceneResolutionRequest): SceneResolutionResult? {
        val input =
            request.action.rawInput
                .trim()
                .trimEnd('.', '!', '?')
                .lowercase()
        val held =
            request.character
                ?.inventory
                .orEmpty()
                .map { it.id }
                .toSet()
        return when (request.scene?.id) {
            ArchiveCaravanChoice.SCENE_ID -> travel(request, input, held)
            checkpoint.id -> handleCheckpoint(request, input, held)
            else -> null
        }
    }

    private fun travel(
        request: SceneResolutionRequest,
        input: String,
        held: Set<String>,
    ): SceneResolutionResult? {
        if (request.action.type != ActionType.CUSTOM || input != TRAVEL) return null
        val route =
            routes.values.singleOrNull { it.requiredItem in held }
                ?: return request.feedback(
                    "Choose what to do with the caravan page at the Archive ledger first.",
                    outcome = AuthoredOutcome.WEIGH_CHOICE_FIRST,
                )
        return request.feedback(
            "You reach North Weighstation. ${route.instruction}",
            destination = checkpoint,
            outcome =
                if (route.requiredItem == ArchiveCaravanChoice.WRIT_ID) {
                    AuthoredOutcome.TRAVEL_WRIT
                } else {
                    AuthoredOutcome.TRAVEL_EVIDENCE
                },
        )
    }

    private fun handleCheckpoint(
        request: SceneResolutionRequest,
        input: String,
        held: Set<String>,
    ): SceneResolutionResult? {
        if (request.action.type == ActionType.INSPECT) {
            val hint = routes.values.singleOrNull { it.requiredItem in held }?.instruction
            return request.feedback(
                hint ?: "The weighstation requires original caravan evidence or a stamped writ.",
                outcome =
                    when {
                        ArchiveCaravanChoice.WRIT_ID in held -> AuthoredOutcome.HINT_WRIT
                        ArchiveCaravanChoice.EVIDENCE_ID in held -> AuthoredOutcome.HINT_EVIDENCE
                        else -> AuthoredOutcome.HINT_MISSING
                    },
            )
        }

        if (request.action.type != ActionType.USE_ITEM) return null
        val route = routes[input]
        if (route == null || route.requiredItem !in held) {
            return request.feedback(
                "That does not clear the checkpoint. Inspect the weighstation for your options.",
                outcome = AuthoredOutcome.CHECKPOINT_DENIED,
            )
        }

        val summary = "${route.outcome} ${route.reward.description} The caravan trail continues in the next chapter."
        return request.feedback(
            summary,
            destination = riverFork,
            reward = route.reward,
            outcome =
                if (route.requiredItem == ArchiveCaravanChoice.WRIT_ID) {
                    AuthoredOutcome.CLEAR_WRIT
                } else {
                    AuthoredOutcome.CLEAR_EVIDENCE
                },
        )
    }

    private fun SceneResolutionRequest.feedback(
        summary: String,
        destination: Scene? = null,
        reward: InventoryItem? = null,
        outcome: AuthoredOutcome,
    ): SceneResolutionResult =
        SceneResolutionResult(
            scene = scene,
            action = action,
            success = destination != null || action.type == ActionType.INSPECT,
            mechanicalSummary = summary,
            storyEntries = listOf(StoryEntry("weighstation-route", StoryEntryType.SYSTEM_PROMPT, summary)),
            grantedItem = reward,
            destinationScene = destination,
            authoredOutcome = outcome,
        )

    private data class Route(
        val requiredItem: String,
        val instruction: String,
        val reward: InventoryItem,
        val outcome: String,
    )
}
