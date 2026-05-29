package dev.picon.mobile.ondevice.kataribenano.memory.model

data class EmbeddingVector(
    val values: List<Float>,
) {
    val dimensions: Int get() = values.size
}
