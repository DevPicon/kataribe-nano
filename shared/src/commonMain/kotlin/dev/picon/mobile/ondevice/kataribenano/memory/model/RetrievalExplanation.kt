package dev.picon.mobile.ondevice.kataribenano.memory.model

data class RetrievalExplanation(
    val entryId: String,
    val keywordScore: Float,
    val semanticScore: Float,
    val finalScore: Float,
    val mode: RetrievalMode,
)
