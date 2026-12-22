package dev.picon.mobile.ondevice.kataribenano.game.engine

import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

/** Recognizes a request to see the whole scene. Examining one object in it is not such a request. */
internal object SceneLook {
    private const val PLACE = "(?:room|area|place|scene|chamber|surroundings)"
    private val request =
        Regex(
            """(?:i )?(?:take a )?look (?:all )?around(?: me| here| again)?|""" +
                """(?:i )?(?:look (?:all )?around|look at|inspect|examine|survey|observe|describe|check) """ +
                """(?:the |this |my )?$PLACE|""" +
                """where am i|what (?:do|can) i see(?: here| around me)?|what(?: i)?s around(?: me| here)?|""" +
                """what does (?:the |this )$PLACE look like""",
        )
    private val verb = Regex("""^(?:i )?(?:look around|look at|inspect|examine|survey|observe|describe) (?:the )?""")

    fun isRequested(result: SceneResolutionResult): Boolean {
        if (result.action.type !in setOf(ActionType.CUSTOM, ActionType.INSPECT)) return false
        val text = normalize(result.action.rawInput)
        val title = result.scene?.title?.let(::normalize)
        val named = verb.containsMatchIn(text) && text.replaceFirst(verb, "") == title
        return named || request.matches(text)
    }

    private fun normalize(text: String): String =
        text
            .lowercase()
            .replace(Regex("['’]"), "")
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() }
            .joinToString(" ")
}
