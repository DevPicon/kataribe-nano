package dev.picon.mobile.ondevice.kataribenano.game.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType

/** The page and mutually exclusive outcomes live in the campaign's existing saved inventory. */
internal object ArchiveCaravanChoice {
    const val SCENE_ID = "inner-archive"
    const val LEDGER_ID = "archive-ledger"
    const val EVIDENCE_ID = "caravan-evidence"
    const val WRIT_ID = "custodian-writ"
    private const val KEEP = "keep the caravan page at the archive ledger"
    private const val HAND_OVER = "hand the caravan page to the custodian at the archive ledger"
    private const val LEAD = "The missing caravan was last recorded at the North Weighstation."
    private val page = InventoryItem("caravan-page", "Caravan page", LEAD)
    private val evidence = InventoryItem(EVIDENCE_ID, "Filed caravan evidence", LEAD)
    private val writ =
        InventoryItem(
            WRIT_ID,
            "Custodian's writ",
            "A stamped credential authorizing a records request in the custodian's name.",
        )
    val items = listOf(page, evidence, writ)
    private const val OPTIONS =
        "Choose Use Item and enter ‘Keep the caravan page at the Archive ledger’ to retain the evidence. " +
            "Or enter ‘Hand the caravan page to the custodian at the Archive ledger’ to trade it for a stamped writ. " +
            "You can decide later, but you cannot undo either choice."

    fun resolve(request: SceneResolutionRequest): SceneResolutionResult? {
        val action = request.action
        val character = request.character ?: return null
        if (request.scene?.id != SCENE_ID || action.target?.type != ActionTargetType.OBJECT ||
            action.target.id != LEDGER_ID
        ) {
            return null
        }

        val held = character.inventory.map { it.id }.toSet()
        val pending = page.id in held
        val decided = evidence.id in held || writ.id in held
        return when (action.type) {
            ActionType.INSPECT -> {
                val summary =
                    if (decided) {
                        "$LEAD Your decision is already recorded. ${NorthWeighstation.TRAVEL_HINT}"
                    } else {
                        "$LEAD $OPTIONS"
                    }
                request.feedback(
                    summary,
                    grant = page.takeUnless { pending || decided },
                    outcome = if (decided) AuthoredOutcome.ARCHIVE_READ_DECIDED else AuthoredOutcome.ARCHIVE_READ,
                )
            }

            ActionType.USE_ITEM -> {
                when {
                    decided -> {
                        request.feedback(
                            "Your decision is already recorded. It cannot be changed.",
                            ok = false,
                            outcome = AuthoredOutcome.CHOICE_LOCKED,
                        )
                    }

                    !pending -> {
                        request.feedback(
                            "Inspect the Archive ledger to read the caravan page first.",
                            outcome = AuthoredOutcome.READ_PAGE_FIRST,
                            ok = false,
                        )
                    }

                    else -> {
                        choose(request)
                    }
                }
            }

            else -> {
                null
            }
        }
    }

    private fun choose(request: SceneResolutionRequest): SceneResolutionResult =
        when (
            request.action.rawInput
                .trim()
                .trimEnd('.', '!', '?')
                .lowercase()
        ) {
            KEEP -> {
                request.feedback(
                    "You keep the original caravan page as evidence. ${NorthWeighstation.TRAVEL_HINT}",
                    outcome = AuthoredOutcome.KEEP_PAGE,
                    grant = evidence,
                    consume = true,
                )
            }

            HAND_OVER -> {
                request.feedback(
                    "The custodian takes the page and gives you a stamped writ. ${NorthWeighstation.TRAVEL_HINT}",
                    outcome = AuthoredOutcome.TRADE_PAGE,
                    grant = writ,
                    consume = true,
                )
            }

            else -> {
                request.feedback(OPTIONS, ok = false, outcome = AuthoredOutcome.CHOICE_HELP)
            }
        }

    private fun SceneResolutionRequest.feedback(
        summary: String,
        ok: Boolean = true,
        grant: InventoryItem? = null,
        consume: Boolean = false,
        outcome: AuthoredOutcome,
    ): SceneResolutionResult =
        SceneResolutionResult(
            scene = scene,
            action = action,
            success = ok,
            mechanicalSummary = summary,
            storyEntries = listOf(StoryEntry(LEDGER_ID, StoryEntryType.SYSTEM_PROMPT, summary)),
            grantedItem = grant,
            consumedItemId = page.id.takeIf { consume },
            authoredOutcome = outcome,
        )
}
