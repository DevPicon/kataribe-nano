package dev.picon.mobile.ondevice.kataribenano.memory.embedding

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

interface IosEmbeddingBridgeFactory {
    fun session(modelPath: String): IosEmbeddingBridgeSession
}

interface IosEmbeddingBridgeSession {
    fun load(): String?

    /** UTF-8 JSON: {"vector":[...]} or {"error":"..."}. */
    fun compute(text: String): String

    fun close()
}

class IosEmbeddingSessionFactory(
    private val bridge: IosEmbeddingBridgeFactory?,
) : BlockingEmbeddingSessionFactory {
    override fun create(modelPath: String): BlockingEmbeddingSession {
        val session = checkNotNull(bridge) { "iOS embedding bridge is unavailable" }.session(modelPath)
        return object : BlockingEmbeddingSession {
            override fun load() {
                session.load()?.let { error(it) }
            }

            override fun compute(formattedText: String): List<Float> {
                val result = Json.parseToJsonElement(session.compute(formattedText)).jsonObject
                result["error"]?.let { error(it.jsonPrimitive.content) }
                return result.getValue("vector").jsonArray.map { it.jsonPrimitive.float }
            }

            override fun close() {
                session.close()
            }
        }
    }
}
