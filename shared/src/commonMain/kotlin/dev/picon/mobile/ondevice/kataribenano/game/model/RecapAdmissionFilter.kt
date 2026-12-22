package dev.picon.mobile.ondevice.kataribenano.game.model

import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

/**
 * Deterministic filter that decides whether a resolved turn produces a
 * narrative event worth adding to short-term recap.
 *
 * Prevents transcript-lite accumulation: low-signal exploration actions
 * (inspect, look around, idle wait) do not enter recap by default. Only
 * turns that introduce meaningful consequences are admitted.
 *
 * No NLP, no embeddings, no model inference. All rules are deterministic
 * and based on [SceneResolutionResult] fields.
 */
object RecapAdmissionFilter {
    // ActionTypes that do not enter recap unless they produce a meaningful outcome.
    private val DEFAULT_EXCLUSIONS = setOf(ActionType.INSPECT)

    // Successful excluded actions at or above this DC are considered meaningful discoveries.
    internal const val MEANINGFUL_DC_THRESHOLD = 14

    /**
     * Returns `true` when [resolution] represents a narrative event worth recording
     * in the short-term recap. Returns `false` for routine low-signal turns.
     *
     * Non-excluded action types are always admitted.
     * Excluded types are admitted only when [isMeaningfulOutcome] is true.
     */
    fun shouldAdmit(resolution: SceneResolutionResult): Boolean {
        if (resolution.action.type == ActionType.CUSTOM) {
            // A raw request/question is not an executed event. Keep authored changes and resolved checks.
            return listOf(
                resolution.destinationScene,
                resolution.grantedItem,
                resolution.consumedItemId,
                resolution.learnedDialogueFact,
                resolution.diceResolution,
            ).any { it != null }
        }
        if (resolution.action.type == ActionType.USE_ITEM) {
            // Without an authored outcome or an item/scene change, nothing was used.
            return listOf(
                resolution.authoredOutcome,
                resolution.destinationScene,
                resolution.grantedItem,
                resolution.consumedItemId,
            ).any { it != null }
        }
        return if (resolution.action.type !in DEFAULT_EXCLUSIONS) {
            true
        } else {
            isMeaningfulOutcome(resolution)
        }
    }

    /**
     * Returns `true` when an excluded action produced a result significant enough
     * to warrant a recap entry.
     *
     * Rules:
     * - Failures are always excluded (no meaningful discovery was made).
     * - Success at DC >= [MEANINGFUL_DC_THRESHOLD] implies a genuinely difficult
     *   check was overcome — a hidden or hard-to-find outcome.
     * - Success on a named target implies a specific, noteworthy interaction.
     */
    private fun isMeaningfulOutcome(resolution: SceneResolutionResult): Boolean {
        if (!resolution.success) return false
        val highDcSuccess = (resolution.difficultyClass ?: 0) >= MEANINGFUL_DC_THRESHOLD
        val hasNamedTarget = resolution.action.target != null
        return highDcSuccess || hasNamedTarget
    }
}
