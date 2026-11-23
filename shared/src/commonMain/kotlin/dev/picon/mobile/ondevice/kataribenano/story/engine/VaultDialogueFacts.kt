package dev.picon.mobile.ondevice.kataribenano.story.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.DialogueFact
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

/** Authored facts for the Vault Antechamber's Whispering custodian. */
internal object VaultDialogueFacts {
    const val SCENE_ID = "vault-antechamber"
    private const val FACT_PREFIX = "$SCENE_ID:whispering-custodian:"
    const val BRASS_KEY_FACT_ID = FACT_PREFIX + "brass-key"
    private val floorWarning =
        DialogueFact(
            id = FACT_PREFIX + "sigil-floor-warning",
            statement = "The Whispering custodian warned that the sigil floor's runes flare when touched.",
        )
    private val brassKeyHint =
        DialogueFact(
            id = BRASS_KEY_FACT_ID,
            statement = "The Whispering custodian explained that a brass key opens the sealed obsidian gate.",
        )
    private val brassKey = Regex("""\bbrass[\s-]+key\b""", RegexOption.IGNORE_CASE)
    private val floorRequest =
        Regex(
            """(?:check (?:the |those )?(?:floor runes|sigil floor) for danger|""" +
                """(?:recall|remember) (?:the )?(?:floor runes|sigil floor)(?: warning)?)[.!?]?""",
            RegexOption.IGNORE_CASE,
        )
    private val keyRequest =
        Regex(
            """(?:(?:can|could|does|will) (?:a |the )?brass[\s-]+key (?:open|unlock) """ +
                """(?:(?:the |this |that )?(?:sealed )?(?:obsidian )?(?:door|gate))|""" +
                """(?:recall|remember) (?:the )?brass[\s-]+key(?: clue| hint)?)[.!?]?""",
            RegexOption.IGNORE_CASE,
        )

    fun forConversation(topic: String): DialogueFact =
        if (brassKey.containsMatchIn(topic)) brassKeyHint else floorWarning

    fun recalledFact(
        resolution: SceneResolutionResult,
        retrievedLore: List<RetrievedMemory>,
        memoryScopeId: String,
    ): DialogueFact? {
        val action = resolution.action
        if (action.type !in setOf(ActionType.INSPECT, ActionType.CUSTOM)) return null
        val requested = requestedFact(action.rawInput) ?: return null
        val unscopedId = "dialogue:${requested.id}"
        val expectedId = if (memoryScopeId.isEmpty()) unscopedId else "$unscopedId:$memoryScopeId"
        return requested.takeIf {
            retrievedLore.any { hit ->
                val entry = hit.entry
                entry.id == expectedId &&
                    entry.memoryScopeId == memoryScopeId &&
                    entry.sourceSceneId == SCENE_ID &&
                    "authored-fact" in entry.tags &&
                    entry.content == requested.statement
            }
        }
    }

    private fun requestedFact(text: String): DialogueFact? =
        when {
            floorRequest.matches(text.trim()) -> floorWarning
            keyRequest.matches(text.trim()) -> brassKeyHint
            else -> null
        }
}
