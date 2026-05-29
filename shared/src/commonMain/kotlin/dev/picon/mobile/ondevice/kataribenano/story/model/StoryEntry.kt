package dev.picon.mobile.ondevice.kataribenano.story.model

data class StoryEntry(
    val id: String = "",
    val type: StoryEntryType = StoryEntryType.NARRATION,
    val text: String = "",
)
