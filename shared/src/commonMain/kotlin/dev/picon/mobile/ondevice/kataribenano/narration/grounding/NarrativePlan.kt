package dev.picon.mobile.ondevice.kataribenano.narration.grounding

/** Only finite presentation choices and turn-local references can cross the generation boundary. */
enum class NarrativeTone { DIRECT, REFLECTIVE, TENSE }

enum class NarrativeDelivery { MODEL_PLAN, ENGINE_REPAIR }

data class NarrativeDiagnostics(
    val delivery: NarrativeDelivery,
    val rawResponse: String,
    val issues: List<String>,
    val selectedReferences: List<String>,
    val tone: NarrativeTone,
)

internal data class NarrativeAtom(
    val id: String,
    val text: String,
)

internal data class NarrativePlan(
    val tone: NarrativeTone,
    val beats: List<String>,
)

internal data class PlanCheck(
    val plan: NarrativePlan?,
    val issues: List<String>,
    val candidate: NarrativePlan? = null,
)
