package dev.picon.mobile.ondevice.kataribenano.game.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecapStateTest {

    // — RecapEntry construction —

    @Test
    fun recapEntryValidConstruction() {
        val entry = RecapEntry(
            id = "e1",
            summary = "Mira crossed the bridge.",
            importance = 0.6f,
        )
        assertEquals("e1", entry.id)
        assertEquals("Mira crossed the bridge.", entry.summary)
        assertEquals(0.6f, entry.importance)
        assertFalse(entry.shouldPromoteToMemory)
    }

    @Test
    fun recapEntryInvalidImportanceTooLowFails() {
        assertFails {
            RecapEntry(id = "e1", summary = "Some event.", importance = -0.1f)
        }
    }

    @Test
    fun recapEntryInvalidImportanceTooHighFails() {
        assertFails {
            RecapEntry(id = "e1", summary = "Some event.", importance = 1.1f)
        }
    }

    @Test
    fun recapEntryImportanceBoundaryValuesAreValid() {
        RecapEntry(id = "low", summary = "Low.", importance = 0.0f)
        RecapEntry(id = "high", summary = "High.", importance = 1.0f)
    }

    // — RecapState construction —

    @Test
    fun recapStateDefaultsAreCorrect() {
        val state = RecapState()
        assertTrue(state.entries.isEmpty())
        assertEquals(5, state.maxEntries)
    }

    @Test
    fun recapStateInvalidMaxEntriesFails() {
        assertFails { RecapState(maxEntries = 0) }
        assertFails { RecapState(maxEntries = -1) }
    }

    @Test
    fun recapStateMinimalValidState() {
        val state = RecapState(maxEntries = 1)
        assertEquals(1, state.maxEntries)
    }

    // — withEntry —

    @Test
    fun withEntryAddsEntry() {
        val state = RecapState()
        val entry = RecapEntry(id = "e1", summary = "Mira found the key.", importance = 0.5f, createdAtTurn = 1)

        val updated = state.withEntry(entry)

        assertEquals(1, updated.entries.size)
        assertEquals("Mira found the key.", updated.entries.first().summary)
    }

    @Test
    fun withEntryTrimsToMaxEntries() {
        var state = RecapState(maxEntries = 3)
        repeat(5) { i ->
            state = state.withEntry(
                RecapEntry(id = "e$i", summary = "Event $i.", importance = 0.5f, createdAtTurn = i)
            )
        }

        assertEquals(3, state.entries.size)
    }

    @Test
    fun withEntryKeepsHigherImportanceOverLower() {
        val state = RecapState(maxEntries = 1)
        val lowEntry = RecapEntry(id = "low", summary = "Low event.", importance = 0.2f, createdAtTurn = 1)
        val highEntry = RecapEntry(id = "high", summary = "High event.", importance = 0.8f, createdAtTurn = 2)

        val updated = state.withEntry(lowEntry).withEntry(highEntry)

        assertEquals(1, updated.entries.size)
        assertEquals("high", updated.entries.first().id)
    }

    @Test
    fun withEntryKeepsMoreRecentAmongEqualImportance() {
        val state = RecapState(maxEntries = 1)
        val olderEntry = RecapEntry(id = "older", summary = "Older event.", importance = 0.5f, createdAtTurn = 1)
        val newerEntry = RecapEntry(id = "newer", summary = "Newer event.", importance = 0.5f, createdAtTurn = 2)

        val updated = state.withEntry(olderEntry).withEntry(newerEntry)

        assertEquals(1, updated.entries.size)
        assertEquals("newer", updated.entries.first().id)
    }

    @Test
    fun withEntryUpdatesLastUpdatedTurn() {
        val state = RecapState()
        val entry = RecapEntry(id = "e1", summary = "Event.", importance = 0.5f, createdAtTurn = 7)

        val updated = state.withEntry(entry)

        assertEquals(7, updated.lastUpdatedTurn)
    }

    @Test
    fun withEntryUpdatesLastUpdatedSceneId() {
        val state = RecapState()
        val entry = RecapEntry(id = "e1", summary = "Event.", importance = 0.5f, sourceSceneId = "cave-entrance")

        val updated = state.withEntry(entry)

        assertEquals("cave-entrance", updated.lastUpdatedSceneId)
    }

    @Test
    fun withEntryPreservesLastUpdatedTurnWhenNewEntryHasNullCreatedAtTurn() {
        val state = RecapState(lastUpdatedTurn = 3)
        val entry = RecapEntry(id = "e1", summary = "Event with no turn.", importance = 0.5f)

        val updated = state.withEntry(entry)

        assertEquals(3, updated.lastUpdatedTurn)
    }

    @Test
    fun withEntryPreservesLastUpdatedSceneIdWhenNewEntryHasNullSourceSceneId() {
        val state = RecapState(lastUpdatedSceneId = "vault-gate")
        val entry = RecapEntry(id = "e1", summary = "Event with no scene.", importance = 0.5f)

        val updated = state.withEntry(entry)

        assertEquals("vault-gate", updated.lastUpdatedSceneId)
    }

    // — toRecapString —

    @Test
    fun toRecapStringReturnsEmptyStringWhenNoEntries() {
        assertEquals("", RecapState().toRecapString())
    }

    @Test
    fun toRecapStringSingleEntryEndsWithPeriod() {
        val state = RecapState(
            entries = listOf(
                RecapEntry(id = "e1", summary = "Defeated the bandit", importance = 0.7f),
            )
        )

        assertEquals("Defeated the bandit.", state.toRecapString())
    }

    @Test
    fun toRecapStringTwoEntriesUsesAnd() {
        val state = RecapState(
            entries = listOf(
                RecapEntry(id = "e1", summary = "Mira found the key", importance = 0.7f, createdAtTurn = 1),
                RecapEntry(id = "e2", summary = "The vault opened", importance = 0.6f, createdAtTurn = 2),
            )
        )

        assertEquals("Mira found the key and the vault opened.", state.toRecapString())
    }

    @Test
    fun toRecapStringMultipleEntriesUsesOxfordComma() {
        val state = RecapState(
            entries = listOf(
                RecapEntry(id = "e1", summary = "Defeated the bandit", importance = 0.7f, createdAtTurn = 1),
                RecapEntry(id = "e2", summary = "Found the sigil", importance = 0.6f, createdAtTurn = 2),
                RecapEntry(id = "e3", summary = "Escaped the vault", importance = 0.5f, createdAtTurn = 3),
            )
        )

        assertEquals("Defeated the bandit, found the sigil, and escaped the vault.", state.toRecapString())
    }

    @Test
    fun toRecapStringRendersChronologicallyRegardlessOfStorageOrder() {
        // Stored in importance order: newerEntry (0.8f) before olderEntry (0.5f).
        // Rendering must output olderEntry first (turn 1 before turn 5).
        val state = RecapState(
            entries = listOf(
                RecapEntry(id = "newer", summary = "Found the sigil", importance = 0.8f, createdAtTurn = 5),
                RecapEntry(id = "older", summary = "Defeated the bandit", importance = 0.5f, createdAtTurn = 1),
            )
        )

        assertEquals("Defeated the bandit and found the sigil.", state.toRecapString())
    }

    @Test
    fun toRecapStringStripsTrailingPeriodFromSummary() {
        val state = RecapState(
            entries = listOf(
                RecapEntry(id = "e1", summary = "Mira found the key.", importance = 0.7f),
            )
        )

        // Trailing period is stripped before the terminal period is added, avoiding double period.
        assertEquals("Mira found the key.", state.toRecapString())
    }
}
