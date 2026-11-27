package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

internal object NarrativePlanCodec {
    private val tones = NarrativeTone.entries.map { it.name.lowercase() }.toSet()

    fun validate(
        raw: String,
        required: Set<String>,
        allowed: Set<String>,
    ): PlanCheck {
        if (raw.length > 2048) return invalid("response_too_long")
        val root = readObject(raw) ?: return invalid("malformed_plan")
        val header = headerIssue(root)
        if (header != null) return invalid(header)
        val beats = readBeats(root) ?: return invalid("invalid_beats")
        val issue = referenceIssue(beats, required, allowed)
        val voice = (root.getValue("tone") as JsonPrimitive).content
        val tone = NarrativeTone.entries.first { it.name.lowercase() == voice }
        val candidate = NarrativePlan(tone, beats)
        return when (issue) {
            null -> PlanCheck(candidate, emptyList())
            "missing_engine_effect", "conflicting_answer" -> PlanCheck(null, listOf(issue), candidate)
            else -> invalid(issue)
        }
    }

    private fun readObject(raw: String): JsonObject? {
        val text =
            raw.trim().let {
                when {
                    it.startsWith("```json\n") && it.endsWith("```") -> {
                        it.removePrefix("```json\n").removeSuffix("```").trim()
                    }

                    it.startsWith("```\n") && it.endsWith("```") -> {
                        it.removePrefix("```\n").removeSuffix("```").trim()
                    }

                    else -> {
                        it
                    }
                }
            }
        return try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        }
    }

    private fun headerIssue(root: JsonObject): String? {
        val version = root["version"] as? JsonPrimitive
        val tone = root["tone"] as? JsonPrimitive
        return when {
            root.keys != setOf("version", "tone", "beats") -> "unexpected_fields"
            version?.isString != false || version.intOrNull != 1 -> "unsupported_version"
            tone?.isString != true || tone.content !in tones -> "invalid_tone"
            else -> null
        }
    }

    private fun readBeats(root: JsonObject): List<String>? {
        val values = root["beats"] as? JsonArray ?: return null
        val valid = values.size in 1..9 && values.all { it is JsonPrimitive && it.isString }
        return if (valid) values.map { (it as JsonPrimitive).content } else null
    }

    private fun referenceIssue(
        beats: List<String>,
        required: Set<String>,
        allowed: Set<String>,
    ): String? {
        val loreCount = beats.count { it.startsWith("l") }
        return when {
            beats.distinct().size != beats.size -> "duplicate_reference"
            !allowed.containsAll(beats) -> "unknown_reference"
            !beats.containsAll(required) -> "missing_engine_effect"
            loreCount > 2 -> "too_many_memories"
            "u0" in beats && loreCount > 0 -> "conflicting_answer"
            required.isEmpty() && loreCount == 0 && "u0" !in beats -> "missing_answer"
            else -> null
        }
    }

    private fun invalid(issue: String) = PlanCheck(null, listOf(issue))
}
