package dev.picon.mobile.ondevice.kataribenano.game.model

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameSnapshotTest {

    @Test
    fun snapshotRepresentsRequiredMvpResumeFields() {
        val scene = Scene.create(
            id = "vault-antechamber",
            title = "Vault Antechamber",
            description = "The sealed gate hums with a low warning tone.",
            availableActions = listOf(ActionType.INSPECT, ActionType.TALK),
        )
        val character = PlayerCharacter.create(
            id = "pc-001",
            name = "Mira",
            characterClass = CharacterClass.WIZARD,
            stats = completeStats(),
            inventory = listOf(
                InventoryItem(
                    id = "spellbook",
                    name = "Spellbook",
                    description = "Packed with margin notes and warding formulas.",
                ),
                InventoryItem(
                    id = "ink-kit",
                    name = "Ink Kit",
                    description = "A travel case for notes and sigil sketches.",
                ),
            ),
        )
        val storyLog = listOf(
            StoryEntry(
                id = "story-0",
                type = StoryEntryType.NARRATION,
                text = "The custodian watches from the dark.",
            ),
            StoryEntry(
                id = "story-1",
                type = StoryEntryType.SYSTEM_PROMPT,
                text = "Choose how to approach the gate.",
            ),
        )

        val snapshot = GameSnapshot(
            character = character,
            currentScene = scene,
            storyLog = storyLog,
            progress = GameProgress(
                currentSceneId = scene.id,
                recap = "Mira reached the vault and paused before the gate.",
            ),
            modelReadinessState = ModelReadinessState.READY,
        )

        assertEquals(character, snapshot.character)
        assertEquals(scene, snapshot.currentScene)
        assertEquals(storyLog, snapshot.storyLog)
        assertEquals("Mira reached the vault and paused before the gate.", snapshot.recap)
        assertEquals(scene.id, snapshot.currentSceneId)
        assertEquals(listOf("spellbook", "ink-kit"), snapshot.inventoryItemIds)
        assertEquals(character.loadout.inventoryItemIds, snapshot.loadoutItemIds)
        assertEquals(ModelReadinessState.READY, snapshot.modelReadinessState)
    }

    @Test
    fun snapshotStaysMinimalWithoutAdvancedMemoryStructures() {
        val snapshot = GameSnapshot(
            progress = GameProgress(
                currentSceneId = "gate",
                recap = "The gate is still sealed.",
            ),
        )

        assertEquals("The gate is still sealed.", snapshot.recap)
        assertEquals("gate", snapshot.currentSceneId)
        assertTrue(snapshot.storyLog.isEmpty())
        assertTrue(snapshot.inventoryItemIds.isEmpty())
        assertTrue(snapshot.loadoutItemIds.isEmpty())
    }

    @Test
    fun snapshotPersistsGameProgressVerbatim() {
        val progress = GameProgress(
            currentSceneId = "collapsed-bridge",
            recap = "Mira crossed the bridge and heard movement below.",
        )

        val snapshot = GameSnapshot(progress = progress)

        assertEquals(progress, snapshot.progress)
        assertEquals("collapsed-bridge", snapshot.currentSceneId)
        assertEquals("Mira crossed the bridge and heard movement below.", snapshot.recap)
    }

    @Test
    fun snapshotCanResumeFromProgressWhenScenePayloadIsMissing() {
        val snapshot = GameSnapshot(
            progress = GameProgress(
                currentSceneId = "moonwell",
                recap = "The well is active again.",
            ),
        )

        assertEquals("moonwell", snapshot.currentSceneId)
        assertEquals("The well is active again.", snapshot.recap)
        assertEquals(null, snapshot.currentScene)
    }

    private fun completeStats(): CharacterStats = CharacterStats(
        strength = 8,
        dexterity = 12,
        constitution = 13,
        intelligence = 16,
        wisdom = 14,
        charisma = 10,
    )
}
