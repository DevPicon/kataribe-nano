package dev.picon.mobile.ondevice.kataribenano.memory

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.narration.model.PromptBuildInput
import dev.picon.mobile.ondevice.kataribenano.narration.prompt.JsonPromptBuilder
import dev.picon.mobile.ondevice.kataribenano.narration.prompt.MarkdownPromptBuilder
import dev.picon.mobile.ondevice.kataribenano.narration.prompt.XmlPromptBuilder
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MemoryContractTest {

    // --- MemoryEntry ---

    @Test
    fun memoryEntryCanBeConstructedWithRequiredFields() {
        val entry = MemoryEntry(
            id = "e1",
            content = "The ancient bridge collapsed during the third age.",
        )

        assertEquals("e1", entry.id)
        assertEquals("The ancient bridge collapsed during the third age.", entry.content)
    }

    @Test
    fun memoryEntryHasSensibleDefaults() {
        val entry = MemoryEntry(id = "e2", content = "A forgotten shrine lies east of the river.")

        assertTrue(entry.tags.isEmpty())
        assertEquals(MemoryCategory.GENERAL, entry.category)
        assertEquals(1.0f, entry.importance)
        assertEquals(0L, entry.timestamp)
        assertNull(entry.sourceSceneId)
    }

    @Test
    fun memoryEntryAcceptsAllOptionalFields() {
        val entry = MemoryEntry(
            id = "e3",
            content = "Elara, the innkeeper, remembers the knight with the black shield.",
            tags = listOf("npc", "innkeeper", "knight"),
            category = MemoryCategory.NPC,
            importance = 0.85f,
            timestamp = 1_000_000L,
            sourceSceneId = "scene_tavern",
        )

        assertEquals(listOf("npc", "innkeeper", "knight"), entry.tags)
        assertEquals(MemoryCategory.NPC, entry.category)
        assertEquals(0.85f, entry.importance)
        assertEquals(1_000_000L, entry.timestamp)
        assertEquals("scene_tavern", entry.sourceSceneId)
    }

    // --- MemoryCategory ---

    @Test
    fun memoryCategoryIncludesAllExpectedValues() {
        val categories = MemoryCategory.entries.map { it.name }.toSet()

        assertTrue(categories.contains("WORLD_LORE"))
        assertTrue(categories.contains("NPC"))
        assertTrue(categories.contains("QUEST"))
        assertTrue(categories.contains("CHARACTER"))
        assertTrue(categories.contains("EVENT"))
        assertTrue(categories.contains("GENERAL"))
    }

    // --- EmbeddingVector ---

    @Test
    fun embeddingVectorCanBeConstructed() {
        val vector = EmbeddingVector(values = listOf(0.1f, 0.2f, 0.3f))

        assertEquals(3, vector.dimensions)
        assertEquals(listOf(0.1f, 0.2f, 0.3f), vector.values)
    }

    @Test
    fun embeddingVectorDimensionsMatchValueCount() {
        val vector = EmbeddingVector(values = List(128) { it.toFloat() })

        assertEquals(128, vector.dimensions)
    }

    // --- MemoryQuery ---

    @Test
    fun memoryQueryCanBeConstructedWithText() {
        val query = MemoryQuery(text = "Who is the innkeeper at the Broken Lantern?")

        assertEquals("Who is the innkeeper at the Broken Lantern?", query.text)
        assertTrue(query.tags.isEmpty())
        assertTrue(query.categories.isEmpty())
        assertEquals(5, query.maxResults)
    }

    @Test
    fun memoryQueryAcceptsTagsAndCategoryFilter() {
        val query = MemoryQuery(
            text = "ancient ruins near the river",
            tags = listOf("ruins", "river"),
            categories = listOf(MemoryCategory.WORLD_LORE),
            maxResults = 3,
        )

        assertEquals(listOf("ruins", "river"), query.tags)
        assertEquals(listOf(MemoryCategory.WORLD_LORE), query.categories)
        assertEquals(3, query.maxResults)
    }

    // --- RetrievedMemory ---

    @Test
    fun retrievedMemoryCanBeConstructed() {
        val entry = MemoryEntry(id = "r1", content = "The catacombs run beneath the old chapel.")
        val retrieved = RetrievedMemory(entry = entry, relevanceScore = 0.92f)

        assertEquals(entry, retrieved.entry)
        assertEquals(0.92f, retrieved.relevanceScore)
    }

    @Test
    fun retrievedMemoryListCanBeSortedByRelevanceScore() {
        val low = RetrievedMemory(
            entry = MemoryEntry(id = "low", content = "Distant lore."),
            relevanceScore = 0.3f,
        )
        val high = RetrievedMemory(
            entry = MemoryEntry(id = "high", content = "Highly relevant lore."),
            relevanceScore = 0.95f,
        )
        val mid = RetrievedMemory(
            entry = MemoryEntry(id = "mid", content = "Moderately relevant lore."),
            relevanceScore = 0.6f,
        )

        val sorted = listOf(low, high, mid).sortedByDescending { it.relevanceScore }

        assertEquals("high", sorted[0].entry.id)
        assertEquals("mid", sorted[1].entry.id)
        assertEquals("low", sorted[2].entry.id)
    }

    // --- PromptBuildInput with retrieved lore ---

    @Test
    fun promptBuildInputAcceptsRetrievedLoreWithoutFullTranscript() {
        val lore = listOf(
            RetrievedMemory(
                entry = MemoryEntry(id = "l1", content = "The North Gate was sealed after the plague."),
                relevanceScore = 0.88f,
            ),
        )

        val input = PromptBuildInput(
            resolution = minimalResolution(),
            retrievedLore = lore,
        )

        assertEquals(1, input.retrievedLore.size)
        assertEquals("The North Gate was sealed after the plague.", input.retrievedLore[0].entry.content)
    }

    @Test
    fun promptBuildInputDefaultsToEmptyRetrievedLore() {
        val input = PromptBuildInput(resolution = minimalResolution())

        assertTrue(input.retrievedLore.isEmpty())
    }

    // --- Prompt builders with retrieved lore ---

    @Test
    fun markdownPromptIncludesRetrievedLoreSectionWhenProvided() {
        val input = promptInputWithLore()
        val prompt = MarkdownPromptBuilder().build(input)

        assertTrue(prompt.contains("## Retrieved Lore"), "Expected Markdown prompt to include Retrieved Lore section.")
        assertTrue(prompt.contains("The North Gate was sealed after the plague."))
        assertTrue(prompt.contains("Elara the innkeeper witnessed the siege."))
    }

    @Test
    fun markdownPromptOmitsRetrievedLoreSectionWhenEmpty() {
        val input = PromptBuildInput(resolution = minimalResolution())
        val prompt = MarkdownPromptBuilder().build(input)

        assertFalse(prompt.contains("## Retrieved Lore"), "Expected Markdown prompt to omit Retrieved Lore section when empty.")
    }

    @Test
    fun xmlPromptIncludesRetrievedLoreSectionWhenProvided() {
        val input = promptInputWithLore()
        val prompt = XmlPromptBuilder().build(input)

        assertTrue(prompt.contains("<retrieved_lore>"), "Expected XML prompt to include retrieved_lore tag.")
        assertTrue(prompt.contains("The North Gate was sealed after the plague."))
    }

    @Test
    fun xmlPromptOmitsRetrievedLoreSectionWhenEmpty() {
        val input = PromptBuildInput(resolution = minimalResolution())
        val prompt = XmlPromptBuilder().build(input)

        assertFalse(prompt.contains("<retrieved_lore>"), "Expected XML prompt to omit retrieved_lore tag when empty.")
    }

    @Test
    fun jsonPromptIncludesRetrievedLoreFieldWhenProvided() {
        val input = promptInputWithLore()
        val prompt = JsonPromptBuilder().build(input)

        assertTrue(prompt.contains("\"retrieved_lore\":"), "Expected JSON prompt to include retrieved_lore field.")
        assertTrue(prompt.contains("The North Gate was sealed after the plague."))
    }

    @Test
    fun jsonPromptOmitsRetrievedLoreFieldWhenEmpty() {
        val input = PromptBuildInput(resolution = minimalResolution())
        val prompt = JsonPromptBuilder().build(input)

        assertFalse(prompt.contains("\"retrieved_lore\":"), "Expected JSON prompt to omit retrieved_lore field when empty.")
    }

    @Test
    fun retrievedLoreIsOrderedByRelevanceInPrompt() {
        val input = PromptBuildInput(
            resolution = minimalResolution(),
            retrievedLore = listOf(
                RetrievedMemory(
                    entry = MemoryEntry(id = "low", content = "Low relevance fact."),
                    relevanceScore = 0.3f,
                ),
                RetrievedMemory(
                    entry = MemoryEntry(id = "high", content = "High relevance fact."),
                    relevanceScore = 0.95f,
                ),
            ),
        )

        val prompt = MarkdownPromptBuilder().build(input)

        val highIndex = prompt.indexOf("High relevance fact.")
        val lowIndex = prompt.indexOf("Low relevance fact.")
        assertTrue(highIndex < lowIndex, "Expected higher relevance entry to appear first in prompt.")
    }

    @Test
    fun promptBuildingWithRetrievedLoreDoesNotRequireFullTranscript() {
        val input = PromptBuildInput(
            resolution = minimalResolution(),
            retrievedLore = listOf(
                RetrievedMemory(
                    entry = MemoryEntry(id = "f1", content = "Relevant world fact."),
                    relevanceScore = 0.7f,
                ),
            ),
        )

        val prompt = MarkdownPromptBuilder().build(input)

        assertTrue(prompt.isNotBlank(), "Prompt must not be blank.")
        assertTrue(prompt.contains("No recap provided."), "Prompt must build without a session transcript.")
        assertTrue(prompt.contains("Relevant world fact."), "Prompt must include the retrieved lore fact.")
        assertTrue(prompt.contains("No dice resolution provided."), "Prompt must build without dice history entries.")
    }

    // --- Helpers ---

    private fun minimalResolution(): SceneResolutionResult = SceneResolutionResult(
        scene = Scene.create(
            id = "chapel",
            title = "Old Chapel",
            description = "Dusty pews under a cracked roof.",
        ),
        action = PlayerAction.create(
            type = ActionType.INSPECT,
            rawInput = "Look for markings on the altar",
        ),
        success = false,
        mechanicalSummary = "Inspect found nothing of note.",
    )

    private fun promptInputWithLore(): PromptBuildInput = PromptBuildInput(
        resolution = minimalResolution(),
        character = PlayerCharacter.create(
            name = "Kael",
            characterClass = CharacterClass.FIGHTER,
            stats = CharacterStats(
                strength = 16,
                dexterity = 12,
                constitution = 14,
                intelligence = 10,
                wisdom = 11,
                charisma = 9,
            ),
        ),
        recap = "The group arrived at dusk.",
        retrievedLore = listOf(
            RetrievedMemory(
                entry = MemoryEntry(
                    id = "lore1",
                    content = "The North Gate was sealed after the plague.",
                    category = MemoryCategory.WORLD_LORE,
                ),
                relevanceScore = 0.9f,
            ),
            RetrievedMemory(
                entry = MemoryEntry(
                    id = "lore2",
                    content = "Elara the innkeeper witnessed the siege.",
                    category = MemoryCategory.NPC,
                ),
                relevanceScore = 0.75f,
            ),
        ),
    )
}
