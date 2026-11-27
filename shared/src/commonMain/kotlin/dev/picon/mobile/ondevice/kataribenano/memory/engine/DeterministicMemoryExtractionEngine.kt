package dev.picon.mobile.ondevice.kataribenano.memory.engine

import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryCategory
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryEntry
import dev.picon.mobile.ondevice.kataribenano.memory.model.MemoryExtractionRequest
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.SceneResolutionResult

class DeterministicMemoryExtractionEngine : MemoryExtractionEngine {

    override fun extract(request: MemoryExtractionRequest): List<MemoryEntry> {
        val resolution = request.resolution
        val action = resolution.action

        if (action.rawInput.isBlank()) return emptyList()

        val target = action.target
        val scene = sceneTitle(resolution)

        return when (action.type) {
            ActionType.TALK -> extractTalk(target, scene, resolution)
            ActionType.ATTACK -> extractAttack(target, scene, resolution)
            ActionType.INSPECT -> extractInspect(target, scene, resolution)
            ActionType.USE_ITEM -> extractUseItem(target, scene, resolution)
            ActionType.CAST_SPELL -> extractCastSpell(target, scene, resolution)
            ActionType.SNEAK, ActionType.CUSTOM -> emptyList()
        }
    }

    private fun extractTalk(
        target: ActionTarget?,
        scene: String,
        resolution: SceneResolutionResult,
    ): List<MemoryEntry> {
        val named = namedTarget(target, ActionTargetType.NPC) ?: return emptyList()
        return buildList {
            add(
                MemoryEntry(
                    id = entryId(MemoryCategory.NPC, named),
                    content = "Spoke with $named in $scene.",
                    tags = listOf("npc", "dialogue"),
                    category = MemoryCategory.NPC,
                    importance = 0.7f,
                    sourceSceneId = resolution.scene?.id,
                ),
            )
            resolution.learnedDialogueFact?.let { fact ->
                add(
                    MemoryEntry(
                        id = "dialogue:${fact.id}",
                        content = fact.statement,
                        tags = listOf("npc", "dialogue", "authored-fact"),
                        category = MemoryCategory.WORLD_LORE,
                        sourceSceneId = resolution.scene?.id,
                    ),
                )
            }
        }
    }

    private fun extractAttack(
        target: ActionTarget?,
        scene: String,
        resolution: SceneResolutionResult,
    ): List<MemoryEntry> {
        val named = namedTarget(target, ActionTargetType.CREATURE, ActionTargetType.NPC)
            ?: return emptyList()
        val targetTypeTag = target!!.type.name.lowercase()
        return if (resolution.success) {
            listOf(
                MemoryEntry(
                    id = entryId(MemoryCategory.EVENT, named),
                    content = "Attack check succeeded against $named in $scene.",
                    tags = listOf("combat", targetTypeTag),
                    category = MemoryCategory.EVENT,
                    importance = 0.7f,
                    sourceSceneId = resolution.scene?.id,
                ),
            )
        } else {
            listOf(
                MemoryEntry(
                    id = entryId(MemoryCategory.EVENT, named),
                    content = "Attack check failed against $named in $scene.",
                    tags = listOf("combat", targetTypeTag),
                    category = MemoryCategory.EVENT,
                    importance = 0.5f,
                    sourceSceneId = resolution.scene?.id,
                ),
            )
        }
    }

    private fun extractInspect(
        target: ActionTarget?,
        scene: String,
        resolution: SceneResolutionResult,
    ): List<MemoryEntry> {
        if (!resolution.success) return emptyList()
        target ?: return emptyList()
        val name = target.displayName.takeIf { it.isNotBlank() } ?: return emptyList()

        return when (target.type) {
            ActionTargetType.PLACE -> listOf(
                MemoryEntry(
                    id = entryId(MemoryCategory.WORLD_LORE, name),
                    content = "Examined $name in $scene.",
                    tags = listOf("location", "discovery"),
                    category = MemoryCategory.WORLD_LORE,
                    importance = 0.7f,
                    sourceSceneId = resolution.scene?.id,
                ),
            )
            ActionTargetType.OBJECT -> listOf(
                MemoryEntry(
                    id = entryId(MemoryCategory.WORLD_LORE, name),
                    content = "Inspected $name in $scene.",
                    tags = listOf("object", "discovery"),
                    category = MemoryCategory.WORLD_LORE,
                    importance = 0.5f,
                    sourceSceneId = resolution.scene?.id,
                ),
            )
            ActionTargetType.NPC -> listOf(
                MemoryEntry(
                    id = entryId(MemoryCategory.NPC, name),
                    content = "Observed $name in $scene.",
                    tags = listOf("npc"),
                    category = MemoryCategory.NPC,
                    importance = 0.5f,
                    sourceSceneId = resolution.scene?.id,
                ),
            )
            else -> emptyList()
        }
    }

    private fun extractUseItem(
        target: ActionTarget?,
        scene: String,
        resolution: SceneResolutionResult,
    ): List<MemoryEntry> {
        if (!resolution.success) return emptyList()
        val named = namedTarget(target, ActionTargetType.OBJECT) ?: return emptyList()
        return listOf(
            MemoryEntry(
                id = entryId(MemoryCategory.EVENT, named),
                content = "Used $named in $scene.",
                tags = listOf("item"),
                category = MemoryCategory.EVENT,
                importance = 0.5f,
                sourceSceneId = resolution.scene?.id,
            ),
        )
    }

    private fun extractCastSpell(
        target: ActionTarget?,
        scene: String,
        resolution: SceneResolutionResult,
    ): List<MemoryEntry> {
        if (!resolution.success) return emptyList()
        val named = target?.displayName?.takeIf { it.isNotBlank() } ?: return emptyList()
        return listOf(
            MemoryEntry(
                id = entryId(MemoryCategory.EVENT, named),
                content = "Cast a spell on $named in $scene.",
                tags = listOf("spell"),
                category = MemoryCategory.EVENT,
                importance = 0.5f,
                sourceSceneId = resolution.scene?.id,
            ),
        )
    }

    private fun namedTarget(target: ActionTarget?, vararg types: ActionTargetType): String? {
        target ?: return null
        if (target.type !in types) return null
        return target.displayName.takeIf { it.isNotBlank() }
    }

    private fun sceneTitle(resolution: SceneResolutionResult): String =
        resolution.scene?.title ?: "an unknown location"

    private fun entryId(category: MemoryCategory, name: String): String {
        val normalized = name.lowercase()
            .map { c -> if (c.isLetterOrDigit()) c else '-' }
            .joinToString("")
            .split('-')
            .filter { it.isNotEmpty() }
            .joinToString("-")
            .take(40)
        return "${category.name.lowercase()}-$normalized"
    }
}
