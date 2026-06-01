package dev.picon.mobile.ondevice.kataribenano.story.engine

import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SceneTargetResolverTest {

    private val resolver = SceneTargetResolver()

    @Test
    fun talkResolvesNamedNpcTarget() {
        val scene = scene(listOf(npcTarget("seraphine", "Seraphine")))
        val target = resolver.resolveTarget("Talk to Seraphine about the missing relic.", ActionType.TALK, scene)
        assertNotNull(target)
        assertEquals("Seraphine", target.displayName)
        assertEquals(ActionTargetType.NPC, target.type)
    }

    @Test
    fun attackResolvesNamedCreatureTarget() {
        val scene = scene(listOf(creatureTarget("giant-rat", "Giant Rat")))
        val target = resolver.resolveTarget("Attack the Giant Rat in the cellar.", ActionType.ATTACK, scene)
        assertNotNull(target)
        assertEquals("Giant Rat", target.displayName)
        assertEquals(ActionTargetType.CREATURE, target.type)
    }

    @Test
    fun inspectResolvesNamedObjectTarget() {
        val scene = scene(listOf(objectTarget("obsidian-gate", "Obsidian gate")))
        val target = resolver.resolveTarget("Inspect the obsidian gate for hidden symbols.", ActionType.INSPECT, scene)
        assertNotNull(target)
        assertEquals("Obsidian gate", target.displayName)
        assertEquals(ActionTargetType.OBJECT, target.type)
    }

    @Test
    fun inspectResolvesNamedPlaceTarget() {
        val scene = scene(listOf(placeTarget("sigil-floor", "Sigil floor")))
        val target = resolver.resolveTarget("Examine the sigil floor carefully.", ActionType.INSPECT, scene)
        assertNotNull(target)
        assertEquals("Sigil floor", target.displayName)
        assertEquals(ActionTargetType.PLACE, target.type)
    }

    @Test
    fun unknownEntityReturnsNull() {
        val scene = scene(listOf(npcTarget("seraphine", "Seraphine")))
        val target = resolver.resolveTarget("Attack the goblin.", ActionType.ATTACK, scene)
        assertNull(target, "Input naming an entity not in the scene must return null.")
    }

    @Test
    fun ambiguousInputResolvesHighestScoringTargetDeterministically() {
        // "Giant Rat" contributes two tokens ("giant", "rat"); "Seraphine" contributes one.
        val scene = scene(listOf(
            npcTarget("seraphine", "Seraphine"),
            creatureTarget("giant-rat", "Giant Rat"),
        ))
        val first = resolver.resolveTarget("I see Seraphine and the Giant Rat.", ActionType.CUSTOM, scene)
        val second = resolver.resolveTarget("I see Seraphine and the Giant Rat.", ActionType.CUSTOM, scene)
        assertNotNull(first)
        assertEquals(first.id, second?.id, "Same query must always resolve to the same target.")
        assertEquals("giant-rat", first.id, "Higher-overlap target must win the tie-break.")
    }

    @Test
    fun emptySceneReturnsNull() {
        val scene = Scene.create(id = "empty", title = "Empty Room", description = "Nothing here.")
        assertNull(resolver.resolveTarget("Look around.", ActionType.INSPECT, scene))
    }

    @Test
    fun blankInputReturnsNull() {
        val scene = scene(listOf(npcTarget("seraphine", "Seraphine")))
        assertNull(resolver.resolveTarget("", ActionType.TALK, scene))
    }

    @Test
    fun partialDisplayNameTokenStillResolves() {
        // "custodian" in the input matches "Whispering custodian" by token overlap.
        val scene = scene(listOf(npcTarget("whispering-custodian", "Whispering custodian")))
        val target = resolver.resolveTarget("Talk to the custodian about the vault.", ActionType.TALK, scene)
        assertNotNull(target)
        assertEquals("Whispering custodian", target.displayName)
    }

    @Test
    fun matchingIsCaseInsensitive() {
        val scene = scene(listOf(npcTarget("elder-mira", "Elder Mira")))
        val target = resolver.resolveTarget("SPEAK WITH ELDER MIRA.", ActionType.TALK, scene)
        assertNotNull(target)
        assertEquals("Elder Mira", target.displayName)
    }

    @Test
    fun noMatchWhenAllInputTokensTooShort() {
        // All input tokens are 1-2 chars — filtered by the length >= 3 rule.
        val scene = scene(listOf(npcTarget("ali", "Ali")))
        val target = resolver.resolveTarget("Go to.", ActionType.CUSTOM, scene)
        // Neither "Go" nor "to" is >= 3 chars. "Ali" is 3 chars in scene but doesn't appear in input.
        assertNull(target)
    }

    // --- Helpers ---

    private fun scene(targets: List<ActionTarget>): Scene = Scene.create(
        id = "test-scene",
        title = "Test Scene",
        description = "A test location for resolver tests.",
        suggestedTargets = targets,
    )

    private fun npcTarget(id: String, name: String) =
        ActionTarget(type = ActionTargetType.NPC, id = id, displayName = name)

    private fun creatureTarget(id: String, name: String) =
        ActionTarget(type = ActionTargetType.CREATURE, id = id, displayName = name)

    private fun objectTarget(id: String, name: String) =
        ActionTarget(type = ActionTargetType.OBJECT, id = id, displayName = name)

    private fun placeTarget(id: String, name: String) =
        ActionTarget(type = ActionTargetType.PLACE, id = id, displayName = name)
}
