package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

/** Explicit negative effects are essential: an accepted request is not a world-state mutation. */
internal object EngineAuthorityBuilder {
    fun build(result: SceneResolutionResult): String =
        buildString {
            appendLine("This is the complete authorization for this turn; missing effects are forbidden.")
            val destination = result.destinationScene
            if (destination == null) {
                appendLine(
                    "Scene change: NONE. Remain in the current scene; no gate opens, passage " +
                        "appears or journey occurs.",
                )
            } else {
                appendLine("Scene change: ENTER ${destination.title}. ${destination.description}")
                appendLine("Narrate this authorized transition and the mechanical summary, not an additional journey.")
            }
            val granted = result.grantedItem
            appendLine(
                if (granted == null) {
                    "Item gained: NONE. Do not give, find or obtain an item."
                } else {
                    "Item gained: ${granted.name}. ${granted.description}"
                },
            )
            appendLine(
                result.consumedItemId?.let { "Item consumed: $it only. Keep all other held items." }
                    ?: "Item consumed: NONE. No held item is lost, used up, traded or destroyed.",
            )
            appendLine(
                result.learnedDialogueFact?.let { "New confirmed dialogue fact: ${it.statement}" }
                    ?: "New confirmed dialogue fact: NONE. Use information in the mechanical " +
                    "summary or supplied lore only; lore is not activated now.",
            )
            appendLine("No damage, death, new enemy, trap activation, gold, XP or level change was resolved.")
            val inventoryChanged = granted != null || result.consumedItemId != null
            val factOrCheckResolved = result.learnedDialogueFact != null || result.diceResolution != null
            if (destination == null && !inventoryChanged && !factOrCheckResolved) {
                appendLine(
                    "NO WORLD EFFECT was resolved. Acknowledge the request or recall; do not " +
                        "perform a physical action.",
                )
            }
            append(
                "Preserve the resolved success/failure and dice exactly; do not turn " +
                    "conditional knowledge into an event.",
            )
        }
}
