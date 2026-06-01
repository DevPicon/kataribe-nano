package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import dev.picon.mobile.ondevice.kataribenano.narration.model.PromptBuildInput
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NarrativeIntentBuilderTest {

    // --- Action-specific intent content ---

    @Test
    fun talkSuccessIntentEncouragesDialogueAndForwardMotion() {
        val intent = NarrativeIntentBuilder.build(resolution(ActionType.TALK, success = true))
        assertTrue(
            intent.contains("in-character", ignoreCase = true) ||
                intent.contains("conversation", ignoreCase = true) ||
                intent.contains("forward", ignoreCase = true),
            "TALK success intent must encourage dialogue or forward narrative motion.",
        )
        assertFalse(
            intent.contains("resolved successfully", ignoreCase = true),
            "TALK intent must not use generic 'resolved successfully' phrasing.",
        )
    }

    @Test
    fun inspectSuccessIntentEncouragesDiscovery() {
        val intent = NarrativeIntentBuilder.build(resolution(ActionType.INSPECT, success = true))
        assertTrue(
            intent.contains("detail", ignoreCase = true) ||
                intent.contains("clue", ignoreCase = true) ||
                intent.contains("reveal", ignoreCase = true),
            "INSPECT success intent must encourage discovery-oriented narration.",
        )
    }

    @Test
    fun attackSuccessIntentEncouragesCinematicConsequence() {
        val intent = NarrativeIntentBuilder.build(resolution(ActionType.ATTACK, success = true))
        assertTrue(
            intent.contains("reacts", ignoreCase = true) ||
                intent.contains("impact", ignoreCase = true) ||
                intent.contains("consequence", ignoreCase = true),
            "ATTACK success intent must encourage cinematic consequence narration.",
        )
    }

    @Test
    fun customSuccessIntentAvoidsGenericResolvedSuccessfully() {
        val intent = NarrativeIntentBuilder.build(resolution(ActionType.CUSTOM, success = true))
        assertFalse(
            intent.contains("resolved successfully", ignoreCase = true),
            "CUSTOM success intent must not use generic 'resolved successfully' phrasing.",
        )
        assertTrue(
            intent.contains("meaningfully", ignoreCase = true) ||
                intent.contains("advance", ignoreCase = true),
            "CUSTOM intent must encourage meaningful story advancement.",
        )
    }

    // --- Target binding ---

    @Test
    fun intentIncludesResolvedTargetNameWhenPresent() {
        val intent = NarrativeIntentBuilder.build(
            resolution(ActionType.TALK, success = true, targetName = "Whispering custodian"),
        )
        assertContains(intent, "Whispering custodian", message = "Intent must reference the resolved target by name.")
    }

    @Test
    fun intentRemainsValidWithoutNamedTarget() {
        val intent = NarrativeIntentBuilder.build(
            resolution(ActionType.INSPECT, success = true, targetName = null),
        )
        assertTrue(intent.isNotBlank(), "Intent must not be blank even without a named target.")
    }

    // --- Determinism ---

    @Test
    fun narrativeIntentIsDeterministic() {
        val res = resolution(ActionType.TALK, success = true, targetName = "Seraphine")
        assertEquals(
            NarrativeIntentBuilder.build(res),
            NarrativeIntentBuilder.build(res),
            "NarrativeIntentBuilder must produce identical output for identical input.",
        )
    }

    // --- Token budget ---

    @Test
    fun narrativeIntentBudgetIsWithinBoundsForAllActionTypes() {
        ActionType.entries.forEach { actionType ->
            listOf(true, false).forEach { success ->
                val intent = NarrativeIntentBuilder.build(
                    resolution(actionType, success, targetName = "Long Named Target Entity"),
                )
                val estimatedTokens = intent.length / 4
                assertTrue(
                    estimatedTokens <= 120,
                    "Intent for $actionType (success=$success) estimated at $estimatedTokens tokens, must be ≤ 120.",
                )
            }
        }
    }

    // --- Prompt section presence ---

    @Test
    fun narrativeIntentSectionAppearsInMarkdownPrompt() {
        val prompt = MarkdownPromptBuilder().build(promptBuildInput(ActionType.TALK, success = true))
        assertContains(prompt, "## Narrative Intent", message = "Markdown prompt must include the Narrative Intent section.")
    }

    @Test
    fun narrativeIntentSectionAppearsInXmlPrompt() {
        val prompt = XmlPromptBuilder().build(promptBuildInput(ActionType.INSPECT, success = true))
        assertContains(prompt, "<narrative_intent>", message = "XML prompt must include the narrative_intent tag.")
    }

    @Test
    fun narrativeIntentSectionAppearsInJsonPrompt() {
        val prompt = JsonPromptBuilder().build(promptBuildInput(ActionType.ATTACK, success = false))
        assertContains(prompt, "\"narrative_intent\":", message = "JSON prompt must include the narrative_intent field.")
    }

    // --- Section ordering ---

    @Test
    fun narrativeIntentAppearsAfterDiceDataAndBeforeOutputRulesInMarkdown() {
        val prompt = MarkdownPromptBuilder().build(promptBuildInput(ActionType.TALK, success = true))
        val diceIndex = prompt.indexOf("## Resolved Dice/Result Data")
        val intentIndex = prompt.indexOf("## Narrative Intent")
        val rulesIndex = prompt.indexOf("## Output Rules")
        assertTrue(diceIndex < intentIndex, "Narrative Intent must appear after Resolved Dice/Result Data.")
        assertTrue(intentIndex < rulesIndex, "Narrative Intent must appear before Output Rules.")
    }

    // --- Output rules ---

    @Test
    fun outputRulesEncourageStoryAdvancement() {
        val prompt = MarkdownPromptBuilder().build(promptBuildInput(ActionType.CUSTOM, success = true))
        assertContains(
            prompt,
            "move the story world forward",
            message = "Output rules must encourage story advancement, not only mechanical reporting.",
        )
    }

    @Test
    fun outputRulesNoLongerOnlyReflectMechanicalSummary() {
        val prompt = MarkdownPromptBuilder().build(promptBuildInput(ActionType.CUSTOM, success = true))
        assertFalse(
            prompt.contains("Reflect the resolved action and mechanical summary."),
            "Legacy mechanical-only output rule must be replaced by stronger narrative guidance.",
        )
    }

    // --- Helpers ---

    private fun resolution(
        actionType: ActionType,
        success: Boolean,
        targetName: String? = "Test Target",
    ): SceneResolutionResult {
        val target = targetName?.let {
            ActionTarget(type = ActionTargetType.NPC, id = "test-target", displayName = it)
        }
        return SceneResolutionResult(
            scene = Scene.create(id = "test", title = "Test Scene", description = "A test."),
            action = PlayerAction.create(
                type = actionType,
                rawInput = "Perform the action.",
                target = target,
            ),
            success = success,
            mechanicalSummary = "Test summary.",
        )
    }

    private fun promptBuildInput(actionType: ActionType, success: Boolean): PromptBuildInput =
        PromptBuildInput(resolution = resolution(actionType, success))
}
