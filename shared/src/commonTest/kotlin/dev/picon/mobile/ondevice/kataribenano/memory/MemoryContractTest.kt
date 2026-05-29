package dev.picon.mobile.ondevice.kataribenano.memory

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.memory.model.EmbeddingVector
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryQuery
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.memory.model.VectorStoreItem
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
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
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
        assertNull(entry.timestamp)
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

    @Test
    fun memoryEntryTimestampNullMeansUnset() {
        val entry = MemoryEntry(id = "ts1", content = "Fact with no known timestamp.")

        assertNull(entry.timestamp, "Null timestamp means unset, distinct from epoch zero.")
    }

    @Test
    fun memoryEntryTimestampZeroIsValidAndDistinctFromNull() {
        val entry = MemoryEntry(id = "ts2", content = "Fact created at Unix epoch.", timestamp = 0L)

        assertEquals(0L, entry.timestamp)
    }

    // --- MemoryEntry importance validation ---

    @Test
    fun memoryEntryImportanceAtZeroIsValid() {
        val entry = MemoryEntry(id = "imp1", content = "Least important fact.", importance = 0.0f)

        assertEquals(0.0f, entry.importance)
    }

    @Test
    fun memoryEntryImportanceAtOneIsValid() {
        val entry = MemoryEntry(id = "imp2", content = "Most important fact.", importance = 1.0f)

        assertEquals(1.0f, entry.importance)
    }

    @Test
    fun memoryEntryImportanceMidRangeIsValid() {
        val entry = MemoryEntry(id = "imp3", content = "Mid-importance fact.", importance = 0.5f)

        assertEquals(0.5f, entry.importance)
    }

    @Test
    fun memoryEntryImportanceBelowZeroFails() {
        assertFailsWith<IllegalArgumentException> {
            MemoryEntry(id = "imp4", content = "Invalid.", importance = -0.1f)
        }
    }

    @Test
    fun memoryEntryImportanceAboveOneFails() {
        assertFailsWith<IllegalArgumentException> {
            MemoryEntry(id = "imp5", content = "Invalid.", importance = 1.1f)
        }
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

    @Test
    fun embeddingVectorWithZeroValuesHasDimensionsZero() {
        val vector = EmbeddingVector(values = emptyList())

        assertEquals(0, vector.dimensions)
    }

    // --- VectorStoreItem ---

    @Test
    fun vectorStoreItemPairsEntryWithEmbedding() {
        val entry = MemoryEntry(id = "v1", content = "The vault is behind the waterfall.")
        val embedding = EmbeddingVector(values = listOf(0.4f, 0.8f, 0.1f))

        val item = VectorStoreItem(entry = entry, embedding = embedding)

        assertEquals(entry, item.entry)
        assertEquals(embedding, item.embedding)
        assertEquals(3, item.embedding.dimensions)
    }

    @Test
    fun vectorStoreItemEmbeddingDimensionsAreAccessible() {
        val item = VectorStoreItem(
            entry = MemoryEntry(id = "v2", content = "The eastern road is flooded."),
            embedding = EmbeddingVector(values = List(256) { it * 0.001f }),
        )

        assertEquals(256, item.embedding.dimensions)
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

    @Test
    fun memoryQueryEmptyTagsListMeansNoTagFilter() {
        val query = MemoryQuery(text = "anything", tags = emptyList())

        assertTrue(query.tags.isEmpty(), "Empty tags means no tag filter is applied.")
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

    @Test
    fun promptBuildInputDefaultMaxRetrievedLoreIsFive() {
        val input = PromptBuildInput(resolution = minimalResolution())

        assertEquals(5, input.maxRetrievedLore)
        assertEquals(5, PromptBuildInput.DEFAULT_MAX_RETRIEVED_LORE)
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

    // --- Lore cap ---

    @Test
    fun promptBuilderCapsLoreAtDefaultMaximum() {
        val manyEntries = (1..10).map { i ->
            RetrievedMemory(
                entry = MemoryEntry(id = "cap$i", content = "Lore entry $i."),
                relevanceScore = i * 0.1f,
            )
        }

        val input = PromptBuildInput(
            resolution = minimalResolution(),
            retrievedLore = manyEntries,
        )

        val prompt = MarkdownPromptBuilder().build(input)
        val loreCount = prompt.lines().count { it.startsWith("- Lore entry") }

        assertEquals(PromptBuildInput.DEFAULT_MAX_RETRIEVED_LORE, loreCount,
            "Prompt must include at most DEFAULT_MAX_RETRIEVED_LORE lore entries.")
    }

    @Test
    fun promptBuilderKeepsHighestRelevanceEntriesWhenCapping() {
        val manyEntries = (1..10).map { i ->
            RetrievedMemory(
                entry = MemoryEntry(id = "cap$i", content = "Lore entry $i."),
                relevanceScore = i * 0.1f,
            )
        }

        val input = PromptBuildInput(
            resolution = minimalResolution(),
            retrievedLore = manyEntries,
        )

        val prompt = MarkdownPromptBuilder().build(input)

        assertTrue(prompt.contains("Lore entry 10."), "Highest relevance entry (10) must be included.")
        assertTrue(prompt.contains("Lore entry 9."), "Second highest relevance entry (9) must be included.")
        assertTrue(prompt.contains("Lore entry 6."), "5th highest relevance entry (6) must be included.")
        assertFalse(prompt.contains("Lore entry 5."), "6th highest relevance entry (5) must be excluded.")
        assertFalse(prompt.contains("Lore entry 1."), "Lowest relevance entry (1) must be excluded.")
    }

    @Test
    fun promptBuilderRespectsManuallyCappedMaxEntries() {
        val threeEntries = (1..3).map { i ->
            RetrievedMemory(
                entry = MemoryEntry(id = "cap$i", content = "Custom cap entry $i."),
                relevanceScore = i * 0.3f,
            )
        }

        val input = PromptBuildInput(
            resolution = minimalResolution(),
            retrievedLore = threeEntries,
            maxRetrievedLore = 2,
        )

        val prompt = MarkdownPromptBuilder().build(input)
        val loreCount = prompt.lines().count { it.startsWith("- Custom cap entry") }

        assertEquals(2, loreCount, "Prompt must respect manually configured maxRetrievedLore = 2.")
        assertFalse(prompt.contains("Custom cap entry 1."), "Lowest relevance entry must be excluded.")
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
