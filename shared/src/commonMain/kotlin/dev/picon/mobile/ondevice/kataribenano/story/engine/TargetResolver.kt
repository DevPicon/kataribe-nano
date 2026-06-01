package dev.picon.mobile.ondevice.kataribenano.story.engine

import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene

/**
 * Deterministic contract for inferring an [ActionTarget] from a player's raw input and
 * the current scene's known entities.
 *
 * Implementations must be:
 * - Pure computation — no IO, no coroutines, no external calls.
 * - Deterministic — the same input always produces the same result.
 * - Non-invasive — a null result is always valid when no confident match is found.
 *
 * See [SceneTargetResolver] for the MVP implementation.
 */
interface TargetResolver {
    /**
     * Returns the best-matching [ActionTarget] from [scene] for the given [rawInput]
     * and [actionType], or `null` if no confident match is found.
     */
    fun resolveTarget(rawInput: String, actionType: ActionType, scene: Scene): ActionTarget?
}
