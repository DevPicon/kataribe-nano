package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

internal object NarrativeIntentBuilder {

    fun build(resolution: SceneResolutionResult): String {
        val action = resolution.action
        val target = action.target?.displayName
        val success = resolution.success
        return when (action.type) {
            ActionType.TALK -> talkIntent(target, success)
            ActionType.INSPECT -> inspectIntent(target, success)
            ActionType.ATTACK -> attackIntent(target, success)
            ActionType.CAST_SPELL -> castSpellIntent(success)
            ActionType.USE_ITEM -> useItemIntent(target, success)
            ActionType.SNEAK -> sneakIntent(success)
            ActionType.CUSTOM -> customIntent(success)
        }
    }

    private fun talkIntent(target: String?, success: Boolean): String {
        val subject = target ?: "the character"
        return if (success) {
            "The player spoke with $subject. Narrate an in-character response that reveals, implies, or hides information. Include personality and tone. Move the conversation meaningfully forward."
        } else {
            "The player tried to speak with $subject but the attempt failed. Narrate why — reluctance, hostility, distraction, or circumstance."
        }
    }

    private fun inspectIntent(target: String?, success: Boolean): String {
        val subject = target ?: "the area"
        return if (success) {
            "The player examined $subject. Reveal meaningful sensory detail, a hidden clue, or an environmental consequence. Advance atmosphere or tension."
        } else {
            "The player examined $subject but found nothing conclusive. Narrate what limited or obscured the investigation."
        }
    }

    private fun attackIntent(target: String?, success: Boolean): String {
        val subject = target ?: "the target"
        return if (success) {
            "The attack on $subject succeeded. Describe the physical impact, how $subject reacts, and what changes in the moment."
        } else {
            "The attack on $subject failed. Narrate what went wrong — a dodge, deflection, or stumble — and how $subject responds."
        }
    }

    private fun castSpellIntent(success: Boolean): String {
        return if (success) {
            "The spell succeeded. Describe the magical effect with sensory detail: light, sound, or sensation. Narrate how the target or world reacts."
        } else {
            "The spell failed. Narrate what faltered — broken focus, a resisted effect, or an interrupted incantation."
        }
    }

    private fun useItemIntent(target: String?, success: Boolean): String {
        val subject = target ?: "the item"
        return if (success) {
            "The player used $subject successfully. Describe the interaction outcome and what changed in the environment or situation."
        } else {
            "The player attempted to use $subject but it did not work. Narrate the specific reason or consequence."
        }
    }

    private fun sneakIntent(success: Boolean): String {
        return if (success) {
            "The stealth attempt succeeded. Narrate the tension, careful movement, and what the player avoided or slipped past."
        } else {
            "The stealth attempt failed. Narrate the revealing moment — a sound, a shadow, or a stumble — and the immediate reaction."
        }
    }

    private fun customIntent(success: Boolean): String {
        return if (success) {
            "The player's action succeeded. Interpret the player's intent and advance the world meaningfully: reveal, change, or escalate the situation."
        } else {
            "The player's action failed. Narrate the specific consequence or obstacle that blocked the attempt."
        }
    }
}
