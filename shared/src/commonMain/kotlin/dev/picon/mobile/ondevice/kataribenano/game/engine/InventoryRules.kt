package dev.picon.mobile.ondevice.kataribenano.game.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType

/** Possession is decided here, before narration. These results never change the world. */
internal object InventoryRules {
    private val listRequest =
        Regex(
            """(?:what(?: items)? (?:do i (?:have|carry|hold)|am i (?:carrying|holding))|""" +
                """what(?: i)?s in my (?:inventory|bag|pack)|""" +
                """(?:(?:check|show|open|list|inspect|view|look at)(?: me)? )?""" +
                """(?:my |the )?(?:inventory|belongings))(?: right now| now| with me)?""",
        )
    private val possessionRequest =
        Regex("""(?:do i (?:still )?(?:have|carry|hold)|am i (?:still )?(?:carrying|holding)|have i got) (.+)""")

    fun answerQuestion(request: SceneResolutionRequest): SceneResolutionResult? {
        val action = request.action
        if (action.type !in setOf(ActionType.CUSTOM, ActionType.INSPECT, ActionType.USE_ITEM)) return null
        val carried = request.character?.carriedItems ?: return null
        val text =
            action.rawInput
                .trim()
                .trimEnd('.', '!', '?')
                .lowercase()
                .replace(Regex("['’]"), "")
        val summary =
            if (listRequest.matches(text)) carriedSummary(carried) else possessionSummary(text, carried)
        if (summary == null) return null
        // The question's target is dropped: asking about an object must not record it as inspected or used.
        return request.copy(action = action.copy(target = null)).report(summary, success = true)
    }

    fun resolveUse(request: SceneResolutionRequest): SceneResolutionResult? {
        if (request.action.type != ActionType.USE_ITEM) return null
        val carried = request.character?.carriedItems.orEmpty()
        val item = ItemMentions.primary(request.action.rawInput, carried)
        val summary =
            when {
                item == null -> "Name an item you carry. " + carriedSummary(carried)
                carried.none { it.id == item.id } -> "You are not carrying this item: ${item.name}. Nothing happens."
                else -> "You carry this item: ${item.name}. Using it that way has no effect here."
            }
        return request.report(summary, success = false)
    }

    private fun possessionSummary(
        text: String,
        carried: List<InventoryItem>,
    ): String? {
        val subject = possessionRequest.matchEntire(text)?.groupValues?.get(1) ?: return null
        // "Do I have a chance?" is not about an item, so an unrecognized name is left to the normal turn.
        val item = ItemMentions.primary(subject, carried) ?: return null
        return if (carried.any { it.id == item.id }) {
            "Yes. You carry this item: ${item.name}."
        } else {
            "No. You are not carrying this item: ${item.name}."
        }
    }

    private fun carriedSummary(carried: List<InventoryItem>): String =
        if (carried.isEmpty()) "You carry nothing." else "You carry: ${carried.joinToString { it.name }}."

    private fun SceneResolutionRequest.report(
        summary: String,
        success: Boolean,
    ): SceneResolutionResult =
        SceneResolutionResult(
            scene = scene,
            action = action,
            success = success,
            mechanicalSummary = summary,
            storyEntries = listOf(StoryEntry("inventory", StoryEntryType.SYSTEM_PROMPT, summary)),
        )
}
