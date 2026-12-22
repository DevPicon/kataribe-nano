package dev.picon.mobile.ondevice.kataribenano.memory.model

import kotlinx.serialization.Serializable

@Serializable
data class EmbeddingVector(
    val values: List<Float>,
) {
    val dimensions: Int get() = values.size
}
