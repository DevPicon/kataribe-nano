package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.game.engine.ItemMentions
import dev.picon.mobile.ondevice.kataribenano.game.engine.SceneLook
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.narration.model.NarrationOutput
import dev.picon.mobile.ondevice.kataribenano.settings.AppLanguage
import dev.picon.mobile.ondevice.kataribenano.story.model.AuthoredOutcome
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** No generated sentence is rendered. Every material statement is derived from this frozen engine/lore context. */
internal class GroundedNarration(
    private val result: SceneResolutionResult,
    private val character: PlayerCharacter?,
    private val language: AppLanguage,
    retrieved: List<RetrievedMemory>,
) {
    private val looksAround = result.destinationScene == null && SceneLook.isRequested(result)
    private val showsScene = looksAround || result.destinationScene != null
    private val required = engineAtoms()
    private val lore =
        retrieved.sortedByDescending { it.relevanceScore }.take(5).mapIndexed { index, memory ->
            NarrativeAtom(
                "l$index",
                words("You recall: ", "Recuerdas: ", "Você relembra: ") +
                    WorldNarrationWords.text(memory.entry.content, language),
            )
        }
    private val optional: List<NarrativeAtom> =
        buildList {
            addAll(lore)
            // Offered in every turn, but only shown when showsScene. Without it the model stops choosing some
            // relevant memories; see internal-docs/development/increments/narration-12-scene-description.md.
            if (required.none { it.id == "s0" }) sceneAtom(result.destinationScene ?: result.scene)?.let { add(it) }
            if (required.isEmpty()) {
                // Offered only for items the player mentioned, so a held item is not ignored or listed at random.
                ItemMentions
                    .carriedIn(result.action.rawInput, character?.carriedItems.orEmpty())
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString { it.name }
                    ?.let { add(NarrativeAtom("i0", words("You carry: ", "Llevas: ", "Você carrega: ") + it + ".")) }
                add(
                    NarrativeAtom(
                        "u0",
                        words(
                            "You have no confirmed answer to that request.",
                            "No dispones de una respuesta confirmada para esa solicitud.",
                            "Você não dispõe de uma resposta confirmada para essa solicitação.",
                        ),
                    ),
                )
            }
        }
    private val atoms = (required + optional).associateBy { it.id }

    val responseSchema: String = NarrativeResponseSchema.create(atoms.keys, required.map { it.id })

    val request: String =
        buildJsonObject {
            put("required_beats", JsonArray(required.map { JsonPrimitive(it.id) }))
            put("optional_beats", JsonArray(optional.map { JsonPrimitive(it.id) }))
            put(
                "reference_meanings",
                buildJsonObject {
                    required.forEach { put(it.id, it.text) }
                    optional.forEach { put(it.id, it.text) }
                },
            )
        }.toString()

    fun deliver(raw: String): NarrationOutput {
        val checked = NarrativePlanCodec.validate(raw, required.map { it.id }.toSet(), atoms.keys)
        val plan =
            checked.plan ?: repairedCandidate(checked) ?: NarrativePlan(
                NarrativeTone.DIRECT,
                required.map { it.id }.ifEmpty { listOf("u0") },
            )
        // The validator never accepts s0 as the only answer, so something always remains.
        val shown = plan.beats.filter { it != "s0" || showsScene }
        val delivered =
            shown.joinToString(if (plan.tone == NarrativeTone.REFLECTIVE) "\n\n" else " ") {
                atoms.getValue(it).text
            }
        val prefix =
            when {
                checked.plan == null -> {
                    words(
                        "The narrator could not prepare a valid variation. Confirmed result: ",
                        "El narrador no pudo preparar una variante válida. Resultado confirmado: ",
                        "O narrador não conseguiu preparar uma variação válida. Resultado confirmado: ",
                    )
                }

                plan.tone == NarrativeTone.REFLECTIVE -> {
                    words(
                        "For a moment, you take stock. ",
                        "Por un momento, reflexionas. ",
                        "Por um momento, você reflete. ",
                    )
                }

                plan.tone == NarrativeTone.TENSE -> {
                    words(
                        "The moment feels intense. ",
                        "El momento se siente intenso. ",
                        "O momento parece intenso. ",
                    )
                }

                else -> {
                    ""
                }
            }
        return NarrationOutput(
            text = prefix + delivered,
            diagnostics =
                NarrativeDiagnostics(
                    if (checked.plan == null) NarrativeDelivery.ENGINE_REPAIR else NarrativeDelivery.MODEL_PLAN,
                    raw.take(2048),
                    checked.issues,
                    shown,
                    plan.tone,
                ),
        )
    }

    private fun hasConfirmedSuccessEffect(): Boolean {
        val effect =
            listOf(
                result.learnedDialogueFact,
                result.grantedItem,
                result.consumedItemId,
                result.destinationScene,
            ).any { it != null }
        return result.success && effect
    }

    private fun repairedCandidate(checked: PlanCheck): NarrativePlan? {
        val candidate = checked.candidate ?: return null
        val remembers = candidate.beats.any { it.startsWith("l") }
        val references =
            candidate.beats.filterNot { it == "u0" && remembers } +
                required.map { it.id }.filterNot { it in candidate.beats }
        val encoded =
            buildJsonObject {
                put("version", 1)
                put("tone", candidate.tone.name.lowercase())
                put("beats", JsonArray(references.map { JsonPrimitive(it) }))
            }.toString()
        // A repaired candidate must independently pass the same validator before it can be rendered.
        return NarrativePlanCodec.validate(encoded, required.map { it.id }.toSet(), atoms.keys).plan
    }

    private fun engineAtoms(): List<NarrativeAtom> =
        buildList {
            AuthoredOutcomeSchema.validate(result)
            val authored = result.authoredOutcome
            val feedback =
                result.storyEntries.firstOrNull {
                    it.type == StoryEntryType.SYSTEM_PROMPT && it.text == result.mechanicalSummary
                }
            if (authored != null) {
                add(NarrativeAtom("o0", AuthoredNarrationCatalog.text(authored, language)))
            } else if (feedback != null) {
                // Future authored content remains canonical even before a localized catalog entry is added.
                add(NarrativeAtom("o0", feedback.text))
            } else if (result.diceResolution != null && !hasConfirmedSuccessEffect()) {
                add(NarrativeAtom("o0", CheckNarration.text(result, language)))
            }
            result.learnedDialogueFact?.let {
                add(NarrativeAtom("k0", WorldNarrationWords.text(it.statement, language)))
            }
            val exchange = authored in setOf(AuthoredOutcome.KEEP_PAGE, AuthoredOutcome.TRADE_PAGE)
            if (!exchange) inventoryAtoms().forEach { add(it) }
            val destinationInPassage =
                authored in
                    setOf(
                        AuthoredOutcome.GATE_OPEN,
                        AuthoredOutcome.TRAVEL_EVIDENCE,
                        AuthoredOutcome.TRAVEL_WRIT,
                        AuthoredOutcome.CLEAR_EVIDENCE,
                        AuthoredOutcome.CLEAR_WRIT,
                    )
            if (!destinationInPassage) {
                result.destinationScene?.let {
                    add(NarrativeAtom("d0", words("You enter ", "Entras en ", "Você entra em ") + it.title + "."))
                }
            }
            // Asking to see the scene is answered by its description, never by "no confirmed answer".
            if (looksAround) {
                sceneAtom(result.scene)?.let { add(it) }
            }
        }

    private fun sceneAtom(scene: Scene?): NarrativeAtom? =
        scene
            ?.description
            ?.takeIf { it.isNotBlank() }
            ?.let { NarrativeAtom("s0", WorldNarrationWords.text(it, language)) }

    private fun inventoryAtoms(): List<NarrativeAtom> =
        buildList {
            result.grantedItem?.let {
                val name = WorldNarrationWords.text(it.name, language)
                val description = WorldNarrationWords.text(it.description, language)
                add(
                    NarrativeAtom(
                        "g0",
                        words("You receive: ", "Recibes: ", "Você recebe: ") + name + ". " + description,
                    ),
                )
            }
            result.consumedItemId?.let { id ->
                val source = character?.inventory?.firstOrNull { it.id == id }?.name ?: id
                add(
                    NarrativeAtom(
                        "c0",
                        words(
                            "You no longer carry: ",
                            "Ya no llevas: ",
                            "Você não carrega mais: ",
                        ) + WorldNarrationWords.text(source, language) + ".",
                    ),
                )
            }
        }

    private fun words(
        en: String,
        es: String,
        pt: String,
    ) = NarrativeWords(en, es, pt).inLanguage(language)
}
