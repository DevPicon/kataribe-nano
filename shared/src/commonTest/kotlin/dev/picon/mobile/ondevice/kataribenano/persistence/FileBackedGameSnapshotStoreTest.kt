package dev.picon.mobile.ondevice.kataribenano.persistence

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.game.model.GameProgress
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapEntry
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapState
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileBackedGameSnapshotStoreTest {
    @Test
    fun saveAndLoadRoundTripPreservesTheCompleteSnapshot() {
        val persistence = FakeGameSnapshotPersistence()
        val store = FileBackedGameSnapshotStore(persistence)
        val expected = snapshot()

        runSuspend { store.save(expected) }
        val actual = runSuspend { store.load() }

        assertEquals(expected, actual)
        assertTrue(persistence.lastWrite.contains("\"schemaVersion\":1"))
        assertEquals(1, persistence.atomicWriteCount)
    }

    @Test
    fun corruptContentReturnsNullAndLeavesIssueObservable() {
        val persistence = FakeGameSnapshotPersistence(raw = "not-json")
        val store = FileBackedGameSnapshotStore(persistence)

        assertNull(runSuspend { store.load() })
        assertEquals(GameSnapshotLoadIssue.CORRUPT, store.lastLoadIssue)
    }

    @Test
    fun unsupportedSchemaReturnsNullWithoutReplacingTheFile() {
        val raw =
            """
            {"schemaVersion":99,"snapshot":{}}
            """.trimIndent()
        val persistence = FakeGameSnapshotPersistence(raw = raw)
        val store = FileBackedGameSnapshotStore(persistence)

        assertNull(runSuspend { store.load() })
        assertEquals(GameSnapshotLoadIssue.UNSUPPORTED_VERSION, store.lastLoadIssue)
        assertEquals(raw, persistence.raw)
    }

    @Test
    fun clearDeletesDurableContent() {
        val persistence = FakeGameSnapshotPersistence()
        val store = FileBackedGameSnapshotStore(persistence)

        runSuspend { store.save(snapshot()) }
        assertTrue(runSuspend { store.hasSnapshot() })

        runSuspend { store.clear() }

        assertFalse(runSuspend { store.hasSnapshot() })
        assertNull(runSuspend { store.load() })
        assertEquals(GameSnapshotLoadIssue.MISSING, store.lastLoadIssue)
    }

    private fun snapshot(): GameSnapshot {
        val character =
            PlayerCharacter.create(
                id = "pc-001",
                name = "Mira",
                characterClass = CharacterClass.WIZARD,
                stats =
                    CharacterStats(
                        strength = 8,
                        dexterity = 12,
                        constitution = 13,
                        intelligence = 16,
                        wisdom = 14,
                        charisma = 10,
                    ),
            )
        val action = PlayerAction.create(ActionType.INSPECT, "Inspect the sealed gate.")
        return GameSnapshot(
            character = character,
            currentScene =
                Scene.create(
                    id = "vault-gate",
                    title = "The Sealed Gate",
                    description = "A black gate bars the archive.",
                    availableActions = listOf(ActionType.INSPECT, ActionType.CUSTOM),
                ),
            storyLog =
                listOf(
                    StoryEntry(
                        id = "action-1",
                        type = StoryEntryType.PLAYER_ACTION,
                        text = action.rawInput,
                        action = action,
                    ),
                ),
            progress =
                GameProgress(
                    currentSceneId = "vault-gate",
                    recap = "Mira studies the sealed gate.",
                ),
            recapState =
                RecapState(
                    entries =
                        listOf(
                            RecapEntry(
                                id = "recap-1",
                                summary = "Mira studies the sealed gate.",
                                importance = 0.7f,
                                sourceSceneId = "vault-gate",
                                sourceTurn = 1,
                                createdAtTurn = 1,
                            ),
                        ),
                    currentSceneId = "vault-gate",
                    lastUpdatedTurn = 1,
                    lastUpdatedSceneId = "vault-gate",
                ),
            modelReadinessState = ModelReadinessState.READY,
        )
    }
}

private class FakeGameSnapshotPersistence(
    var raw: String? = null,
) : GameSnapshotPersistence {
    var lastWrite: String = ""
    var atomicWriteCount: Int = 0

    override suspend fun read(): String? = raw

    override suspend fun writeAtomic(content: String) {
        atomicWriteCount += 1
        lastWrite = content
        raw = content
    }

    override suspend fun delete() {
        raw = null
    }
}

private fun <T> runSuspend(block: suspend () -> T): T {
    var completed = false
    var outcome: Result<T>? = null

    block.startCoroutine(
        object : Continuation<T> {
            override val context = EmptyCoroutineContext

            override fun resumeWith(result: Result<T>) {
                completed = true
                outcome = result
            }
        },
    )

    check(completed) { "Suspend block completed without a result." }

    return requireNotNull(outcome).getOrThrow()
}
