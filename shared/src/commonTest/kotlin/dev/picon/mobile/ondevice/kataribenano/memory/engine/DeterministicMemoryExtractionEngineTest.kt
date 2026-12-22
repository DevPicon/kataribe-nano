package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryExtractionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeterministicMemoryExtractionEngineTest {

    private val engine = DeterministicMemoryExtractionEngine()

    // --- TALK ---

    @Test
    fun talkWithNamedNpcProducesNpcEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.TALK,
                rawInput = "Ask the innkeeper about the missing cart.",
                targetType = ActionTargetType.NPC,
                targetName = "Old Harlan",
            ),
        )

        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals(MemoryCategory.NPC, entry.category)
        assertContains(entry.content, "Old Harlan")
        assertContains(entry.content, "Tavern Commons")
        assertContains(entry.tags, "npc")
        assertContains(entry.tags, "dialogue")
        assertEquals(0.7f, entry.importance)
    }

    @Test
    fun talkEntryIdIsDeterministicForSameName() {
        val entries1 = engine.extract(request(ActionType.TALK, "Say hello.", ActionTargetType.NPC, "Old Harlan"))
        val entries2 = engine.extract(request(ActionType.TALK, "Ask something.", ActionTargetType.NPC, "Old Harlan"))
        assertEquals(entries1.first().id, entries2.first().id)
    }

    @Test
    fun talkWithNoTargetProducesNoEntry() {
        val entries = engine.extract(
            request(type = ActionType.TALK, rawInput = "Say something into the void.", targetType = null),
        )
        assertTrue(entries.isEmpty())
    }

    @Test
    fun talkSucceedsEvenWhenResolutionFails() {
        val entries = engine.extract(
            request(
                type = ActionType.TALK,
                rawInput = "Try to negotiate with the merchant.",
                targetType = ActionTargetType.NPC,
                targetName = "Gruff Merchant",
                success = false,
            ),
        )
        assertEquals(1, entries.size)
    }

    // --- ATTACK ---

    @Test
    fun attackSuccessOnCreatureRecordsCheckNotDefeat() {
        val entries = engine.extract(
            request(
                type = ActionType.ATTACK,
                rawInput = "Lunge at the rat.",
                targetType = ActionTargetType.CREATURE,
                targetName = "Giant Rat",
                success = true,
            ),
        )

        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals(MemoryCategory.EVENT, entry.category)
        assertContains(entry.content, "Attack check succeeded")
        assertContains(entry.content, "Giant Rat")
        assertContains(entry.tags, "combat")
        assertContains(entry.tags, "creature")
        assertEquals(0.7f, entry.importance)
    }

    @Test
    fun attackFailureOnCreatureProducesFailedEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.ATTACK,
                rawInput = "Swing at the ghoul.",
                targetType = ActionTargetType.CREATURE,
                targetName = "Hungry Ghoul",
                success = false,
            ),
        )

        assertEquals(1, entries.size)
        val entry = entries.first()
        assertContains(entry.content, "Attack check failed")
        assertEquals(0.5f, entry.importance)
    }

    @Test
    fun attackOnNpcProducesEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.ATTACK,
                rawInput = "Strike the bandit.",
                targetType = ActionTargetType.NPC,
                targetName = "Road Bandit",
                success = true,
            ),
        )

        assertEquals(1, entries.size)
        assertContains(entries.first().tags, "npc")
    }

    @Test
    fun attackWithNoNamedTargetProducesNoEntry() {
        val entries = engine.extract(
            request(type = ActionType.ATTACK, rawInput = "Swing wildly.", targetType = null, success = true),
        )
        assertTrue(entries.isEmpty())
    }

    @Test
    fun attackOnObjectProducesNoEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.ATTACK,
                rawInput = "Smash the barrel.",
                targetType = ActionTargetType.OBJECT,
                targetName = "Old Barrel",
                success = true,
            ),
        )
        assertTrue(entries.isEmpty())
    }

    // --- INSPECT ---

    @Test
    fun inspectSuccessOnPlaceProducesWorldLoreEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.INSPECT,
                rawInput = "Study the old ruin.",
                targetType = ActionTargetType.PLACE,
                targetName = "Ancient Ruin",
                success = true,
            ),
        )

        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals(MemoryCategory.WORLD_LORE, entry.category)
        assertContains(entry.content, "Examined")
        assertContains(entry.content, "Ancient Ruin")
        assertContains(entry.tags, "location")
        assertContains(entry.tags, "discovery")
        assertEquals(0.7f, entry.importance)
    }

    @Test
    fun inspectSuccessOnObjectProducesWorldLoreEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.INSPECT,
                rawInput = "Examine the strange chest.",
                targetType = ActionTargetType.OBJECT,
                targetName = "Strange Chest",
                success = true,
            ),
        )

        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals(MemoryCategory.WORLD_LORE, entry.category)
        assertContains(entry.content, "Inspected")
        assertContains(entry.tags, "object")
        assertEquals(0.5f, entry.importance)
    }

    @Test
    fun inspectSuccessOnNpcProducesNpcEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.INSPECT,
                rawInput = "Study the guard's armor.",
                targetType = ActionTargetType.NPC,
                targetName = "Tower Guard",
                success = true,
            ),
        )

        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals(MemoryCategory.NPC, entry.category)
        assertContains(entry.content, "Observed")
        assertContains(entry.tags, "npc")
    }

    @Test
    fun inspectFailureProducesNoEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.INSPECT,
                rawInput = "Look around carefully.",
                targetType = ActionTargetType.PLACE,
                targetName = "Dark Corridor",
                success = false,
            ),
        )
        assertTrue(entries.isEmpty())
    }

    @Test
    fun inspectWithNoNamedTargetProducesNoEntry() {
        val entries = engine.extract(
            request(type = ActionType.INSPECT, rawInput = "Look around.", targetType = null, success = true),
        )
        assertTrue(entries.isEmpty())
    }

    // --- USE_ITEM ---

    @Test
    fun useItemSuccessOnObjectProducesEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.USE_ITEM,
                rawInput = "Use the key on the lock.",
                targetType = ActionTargetType.OBJECT,
                targetName = "Iron Key",
                success = true,
            ),
        )

        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals(MemoryCategory.EVENT, entry.category)
        assertContains(entry.content, "Used")
        assertContains(entry.content, "Iron Key")
        assertContains(entry.tags, "item")
        assertEquals(0.5f, entry.importance)
    }

    @Test
    fun useItemFailureProducesNoEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.USE_ITEM,
                rawInput = "Try to use the rusty lever.",
                targetType = ActionTargetType.OBJECT,
                targetName = "Rusty Lever",
                success = false,
            ),
        )
        assertTrue(entries.isEmpty())
    }

    // --- CAST_SPELL ---

    @Test
    fun castSpellSuccessOnNamedTargetProducesEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.CAST_SPELL,
                rawInput = "Cast a fire bolt at the skeleton.",
                targetType = ActionTargetType.CREATURE,
                targetName = "Brittle Skeleton",
                success = true,
            ),
        )

        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals(MemoryCategory.EVENT, entry.category)
        assertContains(entry.content, "Cast a spell on")
        assertContains(entry.content, "Brittle Skeleton")
        assertContains(entry.tags, "spell")
        assertEquals(0.5f, entry.importance)
    }

    @Test
    fun castSpellFailureProducesNoEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.CAST_SPELL,
                rawInput = "Try to cast ice lance.",
                targetType = ActionTargetType.CREATURE,
                targetName = "Brittle Skeleton",
                success = false,
            ),
        )
        assertTrue(entries.isEmpty())
    }

    @Test
    fun castSpellWithNoTargetProducesNoEntry() {
        val entries = engine.extract(
            request(type = ActionType.CAST_SPELL, rawInput = "Cast a ward.", targetType = null, success = true),
        )
        assertTrue(entries.isEmpty())
    }

    // --- SNEAK / CUSTOM ---

    @Test
    fun sneakProducesNoEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.SNEAK,
                rawInput = "Slip past the guard.",
                targetType = ActionTargetType.NPC,
                targetName = "Gate Guard",
                success = true,
            ),
        )
        assertTrue(entries.isEmpty())
    }

    @Test
    fun customActionProducesNoEntry() {
        val entries = engine.extract(
            request(
                type = ActionType.CUSTOM,
                rawInput = "Do something unexpected.",
                targetType = null,
                success = true,
            ),
        )
        assertTrue(entries.isEmpty())
    }

    // --- Placeholder / blank input ---

    @Test
    fun blankRawInputProducesNoEntry() {
        val resolution = SceneResolutionResult(
            scene = scene(),
            action = PlayerAction(),
            success = true,
        )
        val entries = engine.extract(MemoryExtractionRequest(resolution = resolution))
        assertTrue(entries.isEmpty())
    }

    // --- ID and scene propagation ---

    @Test
    fun entryCarriesSourceSceneId() {
        val entries = engine.extract(
            request(
                type = ActionType.TALK,
                rawInput = "Ask about the king.",
                targetType = ActionTargetType.NPC,
                targetName = "Royal Herald",
            ),
        )
        assertEquals("tavern", entries.first().sourceSceneId)
    }

    @Test
    fun entryContentIncludesSceneTitleWhenScenePresent() {
        val entries = engine.extract(
            request(
                type = ActionType.ATTACK,
                rawInput = "Strike the wolf.",
                targetType = ActionTargetType.CREATURE,
                targetName = "Timber Wolf",
                success = true,
            ),
        )
        assertContains(entries.first().content, "Tavern Commons")
    }

    @Test
    fun entryContentUsesFallbackWhenSceneIsNull() {
        val resolution = SceneResolutionResult(
            scene = null,
            action = PlayerAction.create(
                type = ActionType.TALK,
                rawInput = "Speak aloud.",
                target = ActionTarget(type = ActionTargetType.NPC, id = "ghost", displayName = "Wandering Ghost"),
            ),
            success = true,
        )
        val entries = engine.extract(MemoryExtractionRequest(resolution = resolution))
        assertContains(entries.first().content, "an unknown location")
    }

    @Test
    fun entryIdContainsCategoryPrefix() {
        val entries = engine.extract(
            request(
                type = ActionType.TALK,
                rawInput = "Greet the mayor.",
                targetType = ActionTargetType.NPC,
                targetName = "Lord Mayor",
            ),
        )
        assertTrue(entries.first().id.startsWith("npc-"), "Entry ID must start with category prefix.")
    }

    @Test
    fun entryIdNormalizesSpecialCharactersInName() {
        val entries = engine.extract(
            request(
                type = ActionType.TALK,
                rawInput = "Talk to the spirit.",
                targetType = ActionTargetType.NPC,
                targetName = "Spirit of the Lake",
            ),
        )
        val id = entries.first().id
        assertFalse(id.contains(' '), "Entry ID must not contain spaces.")
        assertTrue(id.startsWith("npc-spirit"), "Normalized ID must use lowercase words separated by hyphens.")
    }

    // --- Helpers ---

    private fun scene(): Scene = Scene.create(
        id = "tavern",
        title = "Tavern Commons",
        description = "A warm and smoky room.",
    )

    private fun request(
        type: ActionType,
        rawInput: String,
        targetType: ActionTargetType?,
        targetName: String = "Test Target",
        success: Boolean = true,
    ): MemoryExtractionRequest {
        val target = targetType?.let {
            ActionTarget(type = it, id = targetName.lowercase().replace(' ', '-'), displayName = targetName)
        }
        val resolution = SceneResolutionResult(
            scene = scene(),
            action = PlayerAction.create(type = type, rawInput = rawInput, target = target),
            success = success,
        )
        return MemoryExtractionRequest(resolution = resolution)
    }
}
