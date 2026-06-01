package dev.picon.mobile.ondevice.kataribenano.memory.store

/**
 * Single source of truth for hybrid retrieval scoring weights.
 *
 * Both [InMemoryVectorStore] and [FileBackedVectorStore] apply:
 * ```
 * finalScore = (semanticScore × SEMANTIC_WEIGHT) + (keywordScore × KEYWORD_WEIGHT)
 * ```
 *
 * Weights must remain in sync across all store implementations. Changing a weight
 * here automatically updates both stores and invalidates the [MINIMUM_SCORE]
 * calibration in [dev.picon.mobile.ondevice.kataribenano.memory.engine.DeterministicRetrievalEngine].
 * Update [DeterministicRetrievalEngine.MINIMUM_SCORE] after any weight change.
 */
internal object HybridScoringWeights {
    const val SEMANTIC_WEIGHT = 0.7f
    const val KEYWORD_WEIGHT = 0.3f
}
