package dev.picon.mobile.ondevice.kataribenano.memory.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapState
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

data class MemoryExtractionRequest(
    val resolution: SceneResolutionResult,
    val character: PlayerCharacter? = null,
    val recapState: RecapState = RecapState(),
    val turnNumber: Int? = null,
)
