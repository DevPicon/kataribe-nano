package dev.picon.mobile.ondevice.kataribenano.story.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VaultDialogueFactsTest {
    @Test
    fun clueUsesAuthoredFactNotAnotherCampaignOrNarratorText() {
        val clue = VaultDialogueFacts.forConversation("brass key")
        val hit =
            MemoryEntry(
                id = "dialogue:${clue.id}:current",
                content = clue.statement,
                tags = listOf("authored-fact"),
                sourceSceneId = VaultDialogueFacts.SCENE_ID,
                memoryScopeId = "current",
            )
        val resolution =
            SceneResolutionResult(
                action = PlayerAction.create(ActionType.INSPECT, "Could a brass key unlock this door?"),
            )

        fun recall(entry: MemoryEntry) =
            VaultDialogueFacts.recalledFact(resolution, listOf(RetrievedMemory(entry, 1f)), "current")

        assertEquals(clue, recall(hit))
        assertNull(recall(hit.copy(memoryScopeId = "previous")))
        assertNull(recall(hit.copy(tags = emptyList())))
        assertNull(recall(hit.copy(content = "The key is buried under the old stone.")))
        assertNull(recall(hit.copy(sourceSceneId = "elsewhere")))
    }
}
