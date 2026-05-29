package dev.picon.mobile.ondevice.kataribenano.game.engine

import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

interface ActionResolver {
    suspend fun resolve(request: SceneResolutionRequest): SceneResolutionResult
}
