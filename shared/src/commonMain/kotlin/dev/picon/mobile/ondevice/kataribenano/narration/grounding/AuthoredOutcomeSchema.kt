package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import dev.picon.mobile.ondevice.kataribenano.narration.engine.LocalNarrationException
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

/** Checks presentation metadata against the actual effect fields; it does not re-resolve game rules. */
internal object AuthoredOutcomeSchema {
    private data class Shape(
        val success: Boolean,
        val scene: String? = null,
        val grants: Set<String?> = setOf(null),
        val consumed: String? = null,
    )

    private val shapes =
        mapOf(
            AuthoredOutcome.GATE_MISSING_KEY to Shape(false),
            AuthoredOutcome.GATE_WRONG_USE to Shape(false),
            AuthoredOutcome.GATE_OPEN to Shape(true, "inner-archive"),
            AuthoredOutcome.ARCHIVE_READ to Shape(true, grants = setOf(null, "caravan-page")),
            AuthoredOutcome.ARCHIVE_READ_DECIDED to Shape(true),
            AuthoredOutcome.CHOICE_LOCKED to Shape(false),
            AuthoredOutcome.READ_PAGE_FIRST to Shape(false),
            AuthoredOutcome.KEEP_PAGE to Shape(true, grants = setOf("caravan-evidence"), consumed = "caravan-page"),
            AuthoredOutcome.TRADE_PAGE to Shape(true, grants = setOf("custodian-writ"), consumed = "caravan-page"),
            AuthoredOutcome.CHOICE_HELP to Shape(false),
            AuthoredOutcome.WEIGH_CHOICE_FIRST to Shape(false),
            AuthoredOutcome.TRAVEL_EVIDENCE to Shape(true, "north-weighstation"),
            AuthoredOutcome.TRAVEL_WRIT to Shape(true, "north-weighstation"),
            AuthoredOutcome.HINT_EVIDENCE to Shape(true),
            AuthoredOutcome.HINT_WRIT to Shape(true),
            AuthoredOutcome.HINT_MISSING to Shape(true),
            AuthoredOutcome.CHECKPOINT_DENIED to Shape(false),
            AuthoredOutcome.CLEAR_EVIDENCE to Shape(true, "river-fork", setOf("ford-directions")),
            AuthoredOutcome.CLEAR_WRIT to Shape(true, "river-fork", setOf("ferry-counterseal")),
        )

    fun validate(result: SceneResolutionResult) {
        val outcome = result.authoredOutcome ?: return
        val expected = shapes.getValue(outcome)
        val matches =
            listOf(
                result.success == expected.success,
                result.destinationScene?.id == expected.scene,
                result.grantedItem?.id in expected.grants,
                result.consumedItemId == expected.consumed,
                result.learnedDialogueFact == null,
            ).all { it }
        if (!matches) throw LocalNarrationException("The resolved turn could not be narrated safely.")
    }
}
