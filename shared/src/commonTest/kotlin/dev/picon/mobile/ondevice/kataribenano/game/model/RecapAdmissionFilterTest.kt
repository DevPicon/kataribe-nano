package dev.picon.mobile.ondevice.kataribenano.game.model

import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecapAdmissionFilterTest {
    // — Always-admitted action types —

    @Test
    fun attackAlwaysAdmitted() {
        assertTrue(RecapAdmissionFilter.shouldAdmit(resolution(ActionType.ATTACK, success = true)))
        assertTrue(RecapAdmissionFilter.shouldAdmit(resolution(ActionType.ATTACK, success = false)))
    }

    @Test
    fun talkAlwaysAdmitted() {
        assertTrue(RecapAdmissionFilter.shouldAdmit(resolution(ActionType.TALK, success = true)))
        assertTrue(RecapAdmissionFilter.shouldAdmit(resolution(ActionType.TALK, success = false)))
    }

    @Test
    fun castSpellAlwaysAdmitted() {
        assertTrue(RecapAdmissionFilter.shouldAdmit(resolution(ActionType.CAST_SPELL, success = true)))
        assertTrue(RecapAdmissionFilter.shouldAdmit(resolution(ActionType.CAST_SPELL, success = false)))
    }

    @Test
    fun useItemIsAdmittedOnlyWithAnAuthoredOutcomeOrAnEffect() {
        val withoutEffect = resolution(ActionType.USE_ITEM, success = false)
        assertFalse(RecapAdmissionFilter.shouldAdmit(withoutEffect))
        assertFalse(RecapAdmissionFilter.shouldAdmit(withoutEffect.copy(success = true)))
        assertTrue(
            RecapAdmissionFilter.shouldAdmit(withoutEffect.copy(authoredOutcome = AuthoredOutcome.GATE_WRONG_USE)),
        )
        assertTrue(RecapAdmissionFilter.shouldAdmit(withoutEffect.copy(consumedItemId = "caravan-page")))
    }

    @Test
    fun customRequestWithoutAnEngineEventIsNotAdmitted() {
        assertFalse(RecapAdmissionFilter.shouldAdmit(resolution(ActionType.CUSTOM, success = true)))
    }

    @Test
    fun sneakAlwaysAdmitted() {
        assertTrue(RecapAdmissionFilter.shouldAdmit(resolution(ActionType.SNEAK, success = true)))
        assertTrue(RecapAdmissionFilter.shouldAdmit(resolution(ActionType.SNEAK, success = false)))
    }

    // — INSPECT exclusion rules —

    @Test
    fun inspectWithLowDcNotAdmitted() {
        val result =
            resolution(
                type = ActionType.INSPECT,
                success = true,
                difficultyClass = 11,
            )
        assertFalse(RecapAdmissionFilter.shouldAdmit(result))
    }

    @Test
    fun inspectWithHighDcSuccessAdmitted() {
        val result =
            resolution(
                type = ActionType.INSPECT,
                success = true,
                difficultyClass = RecapAdmissionFilter.MEANINGFUL_DC_THRESHOLD,
            )
        assertTrue(RecapAdmissionFilter.shouldAdmit(result))
    }

    @Test
    fun inspectWithNamedTargetSuccessAdmitted() {
        val result =
            resolution(
                type = ActionType.INSPECT,
                success = true,
                difficultyClass = 11,
                target = ActionTarget(type = ActionTargetType.OBJECT, id = "gate", displayName = "Obsidian gate"),
            )
        assertTrue(RecapAdmissionFilter.shouldAdmit(result))
    }

    @Test
    fun inspectFailureNotAdmitted() {
        // Failures of excluded actions are never meaningful.
        val result =
            resolution(
                type = ActionType.INSPECT,
                success = false,
                difficultyClass = 20,
            )
        assertFalse(RecapAdmissionFilter.shouldAdmit(result))
    }

    @Test
    fun inspectWithNamedTargetButFailureNotAdmitted() {
        val result =
            resolution(
                type = ActionType.INSPECT,
                success = false,
                difficultyClass = 11,
                target = ActionTarget(type = ActionTargetType.OBJECT, id = "gate", displayName = "Obsidian gate"),
            )
        assertFalse(RecapAdmissionFilter.shouldAdmit(result))
    }

    @Test
    fun inspectJustBelowThresholdNotAdmitted() {
        val result =
            resolution(
                type = ActionType.INSPECT,
                success = true,
                difficultyClass = RecapAdmissionFilter.MEANINGFUL_DC_THRESHOLD - 1,
            )
        assertFalse(RecapAdmissionFilter.shouldAdmit(result))
    }

    private fun resolution(
        type: ActionType,
        success: Boolean,
        difficultyClass: Int? = null,
        target: ActionTarget? = null,
    ): SceneResolutionResult =
        SceneResolutionResult(
            action = PlayerAction.create(type = type, rawInput = "action", target = target),
            success = success,
            difficultyClass = difficultyClass,
        )
}
