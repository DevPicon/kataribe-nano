package dev.picon.mobile.ondevice.kataribenano.persistence

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.game.model.GameProgress
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapEntry
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapState
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InMemoryGameSnapshotStoreTest {

    @Test
    fun savingThenLoadingReturnsTheSameSnapshot() {
        val store = InMemoryGameSnapshotStore()
        val snapshot = snapshot(
            sceneId = "vault-gate",
            recap = "Mira holds position at the sealed gate.",
        )

        runSuspend { store.save(snapshot) }

        assertEquals(snapshot, runSuspend { store.load() })
    }

    @Test
    fun loadReturnsNullWhenNoSnapshotExists() {
        val store = InMemoryGameSnapshotStore()

        assertNull(runSuspend { store.load() })
    }

    @Test
    fun hasSnapshotReflectsSavedAndClearedState() {
        val store = InMemoryGameSnapshotStore()

        assertFalse(runSuspend { store.hasSnapshot() })

        runSuspend { store.save(snapshot(sceneId = "bridge", recap = "Mira crossed the bridge.")) }

        assertTrue(runSuspend { store.hasSnapshot() })

        runSuspend { store.clear() }

        assertFalse(runSuspend { store.hasSnapshot() })
    }

    @Test
    fun clearRemovesTheSnapshot() {
        val store = InMemoryGameSnapshotStore(
            initialSnapshot = snapshot(
                sceneId = "camp",
                recap = "The party settled into camp for the night.",
            ),
        )

        runSuspend { store.clear() }

        assertNull(runSuspend { store.load() })
    }

    @Test
    fun savingANewSnapshotOverwritesThePreviousOne() {
        val store = InMemoryGameSnapshotStore(
            initialSnapshot = snapshot(
                sceneId = "gate",
                recap = "The gate is sealed.",
            ),
        )
        val replacement = snapshot(
            sceneId = "sanctum",
            recap = "The sanctum doors are open.",
        )

        runSuspend { store.save(replacement) }

        assertEquals(replacement, runSuspend { store.load() })
    }

    @Test
    fun saveLoadPreservesRecapState() {
        val recapState = RecapState(
            entries = listOf(
                RecapEntry(
                    id = "e1",
                    summary = "Mira found the vault key.",
                    importance = 0.7f,
                    sourceSceneId = "library",
                    createdAtTurn = 3,
                ),
            ),
            currentSceneId = "library",
            lastUpdatedTurn = 3,
        )
        val store = InMemoryGameSnapshotStore()
        val snap = snapshot(sceneId = "library", recap = "Mira found the key.").copy(
            recapState = recapState,
        )

        runSuspend { store.save(snap) }

        assertEquals(recapState, runSuspend { store.load() }?.recapState)
    }

    @Test
    fun overwritePreservesLatestRecapState() {
        val store = InMemoryGameSnapshotStore()
        val firstRecap = RecapState(
            entries = listOf(RecapEntry(id = "r1", summary = "First event.", importance = 0.5f))
        )
        val secondRecap = RecapState(
            entries = listOf(RecapEntry(id = "r2", summary = "Second event.", importance = 0.6f))
        )

        runSuspend { store.save(snapshot("scene-a", "First.").copy(recapState = firstRecap)) }
        runSuspend { store.save(snapshot("scene-b", "Second.").copy(recapState = secondRecap)) }

        val loaded = runSuspend { store.load() }
        assertEquals(secondRecap, loaded?.recapState)
    }

    @Test
    fun clearRemovesRecapState() {
        val store = InMemoryGameSnapshotStore(
            initialSnapshot = snapshot("gate", "Mira stands at the gate.").copy(
                recapState = RecapState(
                    entries = listOf(RecapEntry(id = "e1", summary = "Gate is sealed.", importance = 0.5f))
                )
            )
        )

        runSuspend { store.clear() }

        assertNull(runSuspend { store.load() })
    }

    private fun snapshot(sceneId: String, recap: String): GameSnapshot = GameSnapshot(
        character = PlayerCharacter.create(
            id = "pc-001",
            name = "Mira",
            characterClass = CharacterClass.WIZARD,
            stats = CharacterStats(
                strength = 8,
                dexterity = 12,
                constitution = 13,
                intelligence = 16,
                wisdom = 14,
                charisma = 10,
            ),
        ),
        progress = GameProgress(
            currentSceneId = sceneId,
            recap = recap,
        ),
    )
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
        }
    )

    check(completed) { "Suspend block completed without a result." }

    return requireNotNull(outcome).getOrThrow()
}
