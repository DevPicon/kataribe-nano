package dev.picon.mobile.ondevice.kataribenano.narration.grounding

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NarrativeResponseSchemaTest {
    @Test
    fun everyNativeArrayPassesTheIndependentCommonValidator() {
        for (required in listOf(emptyList(), listOf("o0"), listOf("k0", "g0", "c0", "d0"))) {
            val allowed =
                (
                    required + listOf("l0", "l1", "l2", "l3", "l4", "s0") +
                        if (required.isEmpty()) listOf("u0") else emptyList()
                ).toSet()
            val schema = Json.parseToJsonElement(NarrativeResponseSchema.create(allowed, required)).jsonObject
            val variants =
                schema
                    .getValue(
                        "properties",
                    ).jsonObject
                    .getValue("beats")
                    .jsonObject
                    .getValue("enum")
                    .jsonArray
            assertTrue(variants.size in 1..200)
            for (variant in variants) {
                val raw =
                    buildJsonObject {
                        put("version", 1)
                        put("tone", "direct")
                        put("beats", variant)
                    }.toString()
                assertTrue(NarrativePlanCodec.validate(raw, required.toSet(), allowed).issues.isEmpty(), raw)
                assertEquals(required, variant.jsonArray.take(required.size).map { it.jsonPrimitive.content })
            }
            assertTrue(variants.any { it.jsonArray.any { value -> value.jsonPrimitive.content == "l0" } })
            if (required.isEmpty()) {
                assertTrue(
                    variants.any {
                        it.jsonArray.map { value -> value.jsonPrimitive.content } ==
                            listOf("u0")
                    },
                )
            }
        }
    }

    @Test
    fun schemaVocabularyIsLimitedToFrozenTurnReferences() {
        val schema = Json.parseToJsonElement(NarrativeResponseSchema.create(setOf("o0", "g0", "l0"))).jsonObject
        assertEquals("false", schema.getValue("additionalProperties").jsonPrimitive.content)
        assertEquals(
            listOf("version", "tone", "beats"),
            schema.getValue("required").jsonArray.map { it.jsonPrimitive.content },
        )
        val properties = schema.getValue("properties").jsonObject
        val beats = properties.getValue("beats").jsonObject
        assertEquals(
            listOf("o0", "g0", "l0"),
            beats.getValue("items").jsonObject.getValue("enum").jsonArray.map {
                it.jsonPrimitive.content
            },
        )
        assertEquals("9", beats.getValue("maxItems").jsonPrimitive.content)
        // Native syntax constraints do not replace engine-effect validation.
        assertFalse(
            NarrativePlanCodec
                .validate(
                    """{"version":1,"tone":"direct","beats":["l0"]}""",
                    setOf("o0", "g0"),
                    setOf("o0", "g0", "l0"),
                ).issues
                .isEmpty(),
        )
    }
}
