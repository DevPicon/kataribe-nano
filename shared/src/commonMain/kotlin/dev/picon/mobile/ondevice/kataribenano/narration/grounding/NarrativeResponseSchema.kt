package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Native decoding constrains syntax and available references; the common validator still owns semantics. */
internal object NarrativeResponseSchema {
    fun create(
        references: Set<String>,
        required: List<String> = emptyList(),
    ): String =
        buildJsonObject {
            put("type", "object")
            put("additionalProperties", false)
            put("required", strings(listOf("version", "tone", "beats")))
            put(
                "properties",
                buildJsonObject {
                    put(
                        "version",
                        buildJsonObject {
                            put("type", "integer")
                            put("enum", JsonArray(listOf(JsonPrimitive(1))))
                        },
                    )
                    put(
                        "tone",
                        buildJsonObject {
                            put("type", "string")
                            put("enum", strings(listOf("direct", "reflective", "tense")))
                        },
                    )
                    put(
                        "beats",
                        buildJsonObject {
                            put("type", "array")
                            put("enum", validBeatArrays(references, required))
                            put("minItems", 1)
                            put("maxItems", 9)
                            put(
                                "items",
                                buildJsonObject {
                                    put("type", "string")
                                    put("enum", strings(references.toList()))
                                },
                            )
                        },
                    )
                },
            )
        }.toString()

    private fun validBeatArrays(
        references: Set<String>,
        required: List<String>,
    ): JsonArray {
        val variants = mutableListOf<JsonArray>()
        val optional = references - required.toSet()

        fun visit(selected: List<String>) {
            val beats = required + selected
            val hasAnswer = beats.any { it.startsWith("l") || it == "u0" }
            if (beats.isNotEmpty() && (required.isNotEmpty() || hasAnswer)) variants += strings(beats)
            if (selected.size == 3 || beats.size == 9) return
            for (reference in optional - selected.toSet()) {
                val next = selected + reference
                val loreCount = next.count { it.startsWith("l") }
                val valid = loreCount <= 2 && !("u0" in next && loreCount > 0)
                if (valid) visit(next)
            }
        }
        visit(emptyList())
        return JsonArray(variants)
    }

    private fun strings(values: List<String>) = JsonArray(values.map { JsonPrimitive(it) })
}
