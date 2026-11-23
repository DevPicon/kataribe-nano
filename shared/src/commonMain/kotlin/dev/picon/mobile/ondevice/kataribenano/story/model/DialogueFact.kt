package dev.picon.mobile.ondevice.kataribenano.story.model

/** A fact the rules reveal through a resolved conversation, not narrator output. */
data class DialogueFact(
    val id: String,
    val statement: String,
)
