package dev.picon.mobile.ondevice.kataribenano.story.engine

import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene

/**
 * MVP [TargetResolver] that matches player input against the current scene's
 * [Scene.suggestedTargets] using simple token overlap.
 *
 * **Matching strategy (intentionally simple):**
 * - Both the player input and each candidate target's [ActionTarget.displayName] are
 *   lowercased and split into tokens (alphanumeric runs, length ≥ 3).
 * - The candidate with the highest token overlap count wins.
 * - Ties are broken by order of declaration in [Scene.suggestedTargets].
 * - If no candidate overlaps, returns `null`.
 *
 * **Known limitations (by design):**
 * - No synonym resolution: "the witch" does not match "Seraphine".
 * - No Levenshtein or fuzzy matching.
 * - No semantic embeddings or intent classification.
 * - Entities not in [Scene.suggestedTargets] are never matched.
 *
 * These limitations are intentional. Semantic matching is deferred to a future task
 * when real embedding support is available. This resolver exists to make the memory
 * pipeline functional for named entities that appear in both the scene and the input.
 */
class SceneTargetResolver : TargetResolver {

    override fun resolveTarget(rawInput: String, actionType: ActionType, scene: Scene): ActionTarget? {
        if (rawInput.isBlank()) return null
        val candidates = scene.suggestedTargets
        if (candidates.isEmpty()) return null

        val inputTokens = tokenize(rawInput)
        if (inputTokens.isEmpty()) return null

        return candidates
            .mapNotNull { target ->
                val overlap = tokenize(target.displayName).intersect(inputTokens).size
                if (overlap > 0) target to overlap else null
            }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .toSet()
}
