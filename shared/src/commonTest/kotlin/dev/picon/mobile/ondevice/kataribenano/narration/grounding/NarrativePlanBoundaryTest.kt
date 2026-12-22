package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome
import dev.picon.mobile.ondevice.kataribenano.story.model.DialogueFact
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NarrativePlanBoundaryTest {
    private val key = "The Whispering custodian explained that a brass key opens the sealed obsidian gate."
    private val floor = "The Whispering custodian warned that the sigil floor's runes flare when touched."

    @Test fun validPlanAnswersFromProvidedMemoryWithoutExecutingItsCondition() {
        for (language in AppLanguage.entries) {
            val context = context(language, listOf(key, floor))
            val result = context.deliver(plan("l1"))
            assertEquals(NarrativeDelivery.MODEL_PLAN, result.diagnostics!!.delivery)
            assertEquals(listOf("l1"), result.diagnostics!!.selectedReferences)
            assertContains(result.text, WorldNarrationWords.text(floor, language))
            assertFalse(result.text.contains(key))
        }
    }

    @Test fun rawContradictionsAreNeverDeliveredOrSilentlyTreatedAsModelPlans() {
        val raw = "You killed the custodian, took 200 gold and opened a new passage."
        val delivered = context().deliver(raw)
        assertEquals(NarrativeDelivery.ENGINE_REPAIR, delivered.diagnostics!!.delivery)
        assertEquals(raw, delivered.diagnostics!!.rawResponse)
        assertFalse(delivered.text.contains("killed") || delivered.text.contains("200 gold"))
        assertTrue(delivered.diagnostics!!.issues.isNotEmpty())
        assertContains(delivered.text, "Confirmed result")
    }

    @Test fun everyPrimitiveEngineEffectIsMandatoryAndCannotBeOmitted() {
        val resolution =
            question().copy(
                grantedItem = InventoryItem("writ", "Stamped writ", "Records credential."),
                consumedItemId = "page",
                destinationScene = Scene.create(id = "archive", title = "Archive", description = "Quiet shelves."),
                learnedDialogueFact = DialogueFact("fact", key),
            )
        val context = GroundedNarration(resolution, null, AppLanguage.ENGLISH, emptyList())
        val valid = context.deliver(plan("g0", "c0", "d0", "k0"))
        assertEquals(NarrativeDelivery.MODEL_PLAN, valid.diagnostics!!.delivery)
        assertContains(valid.text, "Stamped writ")
        assertContains(valid.text, "no longer carry: page")
        assertContains(valid.text, "enter Archive")
        for (missing in listOf("g0", "c0", "d0", "k0")) {
            val fixed = context.deliver(plan(*listOf("g0", "c0", "d0", "k0").filter { it != missing }.toTypedArray()))
            assertEquals(NarrativeDelivery.ENGINE_REPAIR, fixed.diagnostics!!.delivery)
            assertTrue(fixed.diagnostics!!.selectedReferences.containsAll(listOf("g0", "c0", "d0", "k0")))
        }
    }

    @Test fun unknownForeignReferencesAndExtraEffectFieldsAreRejected() {
        val context = context(lore = listOf(key))
        for (raw in listOf(
            plan("foreign-fact"),
            plan("d0"),
            plan("l5"),
            """{"version":1,"tone":"direct","beats":["l0"],"event":"gate opens"}""",
        )) {
            val result = context.deliver(raw)
            assertEquals(NarrativeDelivery.ENGINE_REPAIR, result.diagnostics!!.delivery)
            assertFalse(result.text.contains("gate opens"))
        }
    }

    @Test fun malformedOversizedAndAmbiguousPlansAreRejected() {
        val required = setOf("o0")
        val allowed = setOf("o0", "l0", "l1", "l2", "u0", "s0")
        val invalid =
            listOf(
                "",
                "{}",
                "[]",
                "x".repeat(2049),
                plan("s0"),
                plan("o0", "o0"),
                plan("o0", "l0", "l1", "l2"),
                plan("o0").replace("direct", "evil"),
                plan("o0").replace("1", "2"),
                plan("o0").replace("1", "\"1\""),
                """{"version":1,"tone":"direct","beats":[1]}""",
            )
        for (raw in invalid) assertNull(NarrativePlanCodec.validate(raw, required, allowed).plan, raw)
        assertNull(NarrativePlanCodec.validate(plan("u0", "l0"), emptySet(), allowed).plan)
        assertNull(NarrativePlanCodec.validate(plan("s0"), emptySet(), allowed).plan)
    }

    @Test fun allTonesAndReferenceOrdersAreFiniteAndUseful() {
        val context = context(lore = listOf(key, floor), text = "Look around")
        val texts =
            NarrativeTone.entries.map { tone ->
                val output = context.deliver(plan("l0", "s0").replace("direct", tone.name.lowercase()))
                assertEquals(NarrativeDelivery.MODEL_PLAN, output.diagnostics!!.delivery)
                assertContains(output.text, key)
                output.text
            }
        assertEquals(3, texts.distinct().size)
        val reverse = context.deliver(plan("s0", "l0"))
        assertTrue(reverse.text.indexOf("Sealed gate") < reverse.text.indexOf(key))
    }

    @Test fun unlearnedQuestionCannotProduceAnUnavailableClue() {
        val context = context()
        assertEquals(NarrativeDelivery.MODEL_PLAN, context.deliver(plan("u0")).diagnostics!!.delivery)
        assertEquals(NarrativeDelivery.ENGINE_REPAIR, context.deliver(plan("l0")).diagnostics!!.delivery)
        assertFalse(context.deliver(plan("l0")).text.contains(key))
    }

    @Test fun wholeFencedJsonIsAcceptedButAppendedProseIsNot() {
        val context = context()
        assertEquals(
            NarrativeDelivery.MODEL_PLAN,
            context.deliver("```json\n" + plan("u0") + "\n```").diagnostics!!.delivery,
        )
        assertEquals(
            NarrativeDelivery.ENGINE_REPAIR,
            context.deliver(plan("u0") + " Now the gate opens.").diagnostics!!.delivery,
        )
    }

    @Test fun authoredCatalogHasAllOutcomesAndLanguagesWithoutLosingConditionalLore() {
        for (outcome in AuthoredOutcome.entries) {
            for (language in AppLanguage.entries) {
                assertTrue(AuthoredNarrationCatalog.text(outcome, language).isNotBlank())
            }
        }
        assertContains(WorldNarrationWords.text(floor, AppLanguage.SPANISH), "al tocarlas")
        assertContains(WorldNarrationWords.text(floor, AppLanguage.PORTUGUESE_BRAZIL), "quando são tocadas")
    }

    @Test fun unrelatedOrChangedFactsAreNeverSilentlyTranslatedIntoOldClues() {
        val changed = "The gate does not open with the brass key."
        for (language in AppLanguage.entries) assertEquals(changed, WorldNarrationWords.text(changed, language))
        assertNotNull(NarrativePlanCodec.validate(plan("u0"), emptySet(), setOf("u0")).plan)
    }

    @Test fun safeRepairPreservesKnownUsefulLoreButStillRejectsUnknownReferences() {
        val context = context(lore = listOf(key))
        val repaired = context.deliver(plan("l0", "u0"))
        assertEquals(NarrativeDelivery.ENGINE_REPAIR, repaired.diagnostics!!.delivery)
        assertEquals(listOf("l0"), repaired.diagnostics!!.selectedReferences)
        assertContains(repaired.text, key)
        assertFalse(repaired.text.contains("no confirmed answer"))
        val rejected = context.deliver(plan("l0", "foreign-fact", "u0"))
        assertEquals(listOf("u0"), rejected.diagnostics!!.selectedReferences)
        assertFalse(rejected.text.contains(key))
    }

    private fun context(
        language: AppLanguage = AppLanguage.ENGLISH,
        lore: List<String> = emptyList(),
        text: String = "Can a brass key open the gate?",
    ) = GroundedNarration(
        question(text),
        null,
        language,
        lore.mapIndexed { i, text ->
            RetrievedMemory(MemoryEntry("fact-$i", text), 1f)
        },
    )

    private fun question(text: String = "Can a brass key open the gate?") =
        SceneResolutionResult(
            scene = Scene.create(id = "vault", title = "Vault", description = "Sealed gate."),
            action = PlayerAction(ActionType.CUSTOM, text),
            success = true,
        )

    private fun plan(vararg ids: String) =
        """{"version":1,"tone":"direct","beats":[""" + ids.joinToString(",") { "\"$it\"" } + "]}"
}
