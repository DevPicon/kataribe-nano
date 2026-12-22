package dev.picon.mobile.ondevice.kataribenano.ui.model

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.time.Duration
import kotlin.time.TimeMark

data class PreparedStoryTurn(
    val base: StoryUiState,
    val character: PlayerCharacter,
    val action: PlayerAction,
    val resolution: SceneResolutionResult,
)

enum class TurnPhase { NARRATING, NARRATION_FAILED, SAVING, SAVE_FAILED }

/** Session-only state. Neither an unfinished turn nor the next draft is a durable checkpoint. */
data class TurnWork(
    val prepared: PreparedStoryTurn,
    val phase: TurnPhase,
    val startedAt: TimeMark,
    val elapsed: Duration = Duration.ZERO,
    val snapshot: GameSnapshot? = null,
) {
    val isRetryable: Boolean
        get() = phase == TurnPhase.NARRATION_FAILED || phase == TurnPhase.SAVE_FAILED

    fun elapsedSeconds(): Long =
        (if (phase == TurnPhase.NARRATING) startedAt.elapsedNow() else elapsed).inWholeSeconds.coerceAtLeast(0)
}
