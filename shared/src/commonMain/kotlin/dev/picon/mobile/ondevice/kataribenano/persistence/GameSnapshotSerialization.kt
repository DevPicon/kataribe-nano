package dev.picon.mobile.ondevice.kataribenano.persistence

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterClass
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterLoadout
import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStats
import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRollResult
import dev.picon.mobile.ondevice.kataribenano.dice.model.DieRoll
import dev.picon.mobile.ondevice.kataribenano.game.model.GameProgress
import dev.picon.mobile.ondevice.kataribenano.game.model.GameSnapshot
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapEntry
import dev.picon.mobile.ondevice.kataribenano.game.model.RecapState
import dev.picon.mobile.ondevice.kataribenano.modelsetup.model.ModelReadinessState
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTargetType
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntry
import dev.picon.mobile.ondevice.kataribenano.story.model.StoryEntryType
import kotlinx.serialization.Serializable

@Serializable
internal data class PersistedGameSnapshot(
    val schemaVersion: Int,
    val snapshot: GameSnapshotPayload,
)

@Serializable
internal data class GameSnapshotPayload(
    val character: PlayerCharacterPayload? = null,
    val currentScene: ScenePayload? = null,
    val storyLog: List<StoryEntryPayload> = emptyList(),
    val progress: GameProgressPayload = GameProgressPayload(),
    val recapState: RecapStatePayload = RecapStatePayload(),
    val modelReadinessState: String = ModelReadinessState.UNKNOWN.name,
    val memoryScopeId: String = "",
)

@Serializable
internal data class GameProgressPayload(
    val currentSceneId: String = "",
    val recap: String = "",
)

@Serializable
internal data class PlayerCharacterPayload(
    val id: String = "",
    val name: String = "",
    val characterClass: String? = null,
    val stats: CharacterStatsPayload = CharacterStatsPayload(),
    val loadout: CharacterLoadoutPayload = CharacterLoadoutPayload(),
    val inventory: List<InventoryItemPayload> = emptyList(),
)

@Serializable
internal data class CharacterStatsPayload(
    val strength: Int? = null,
    val dexterity: Int? = null,
    val constitution: Int? = null,
    val intelligence: Int? = null,
    val wisdom: Int? = null,
    val charisma: Int? = null,
)

@Serializable
internal data class CharacterLoadoutPayload(
    val characterClass: String? = null,
    val fantasyDescription: String = "",
    val startingWeapon: String = "",
    val startingAbilities: List<String> = emptyList(),
    val inventoryItemIds: List<String> = emptyList(),
)

@Serializable
internal data class InventoryItemPayload(
    val id: String = "",
    val name: String = "",
    val description: String = "",
)

@Serializable
internal data class ScenePayload(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val availableActions: List<String> = emptyList(),
    val suggestedTargets: List<ActionTargetPayload> = emptyList(),
)

@Serializable
internal data class ActionTargetPayload(
    val type: String = ActionTargetType.UNKNOWN.name,
    val id: String? = null,
    val displayName: String = "",
)

@Serializable
internal data class StoryEntryPayload(
    val id: String = "",
    val type: String = StoryEntryType.NARRATION.name,
    val text: String = "",
    val action: PlayerActionPayload? = null,
    val diceResolution: DiceRollResultPayload? = null,
)

@Serializable
internal data class PlayerActionPayload(
    val type: String = ActionType.CUSTOM.name,
    val rawInput: String = "",
    val target: ActionTargetPayload? = null,
    val metadata: Map<String, String> = emptyMap(),
)

@Serializable
internal data class DiceRollResultPayload(
    val roll: DiceRollPayload = DiceRollPayload(),
    val dice: List<DieRollPayload> = emptyList(),
    val total: Int = 0,
)

@Serializable
internal data class DiceRollPayload(
    val diceCount: Int = 1,
    val sides: Int = 6,
    val modifier: Int = 0,
)

@Serializable
internal data class DieRollPayload(
    val sides: Int = 0,
    val value: Int = 0,
)

@Serializable
internal data class RecapStatePayload(
    val entries: List<RecapEntryPayload> = emptyList(),
    val maxEntries: Int = 5,
    val currentSceneId: String? = null,
    val lastUpdatedTurn: Int? = null,
    val lastUpdatedSceneId: String? = null,
)

@Serializable
internal data class RecapEntryPayload(
    val id: String = "",
    val summary: String = "",
    val importance: Float = 0.5f,
    val sourceSceneId: String? = null,
    val sourceTurn: Int? = null,
    val tags: List<String> = emptyList(),
    val createdAtTurn: Int? = null,
    val shouldPromoteToMemory: Boolean = false,
)

internal fun GameSnapshot.toPayload(): GameSnapshotPayload =
    GameSnapshotPayload(
        character = character?.toPayload(),
        currentScene = currentScene?.toPayload(),
        storyLog = storyLog.map(StoryEntry::toPayload),
        progress = progress.toPayload(),
        recapState = recapState.toPayload(),
        modelReadinessState = modelReadinessState.name,
        memoryScopeId = memoryScopeId,
    )

internal fun GameSnapshotPayload.toDomain(): GameSnapshot =
    GameSnapshot(
        character = character?.toDomain(),
        currentScene = currentScene?.toDomain(),
        storyLog = storyLog.map(StoryEntryPayload::toDomain),
        progress = progress.toDomain(),
        recapState = recapState.toDomain(),
        modelReadinessState = ModelReadinessState.valueOf(modelReadinessState),
        memoryScopeId = memoryScopeId,
    )

private fun GameProgress.toPayload() =
    GameProgressPayload(
        currentSceneId = currentSceneId,
        recap = recap,
    )

private fun GameProgressPayload.toDomain() =
    GameProgress(
        currentSceneId = currentSceneId,
        recap = recap,
    )

private fun PlayerCharacter.toPayload() =
    PlayerCharacterPayload(
        id = id,
        name = name,
        characterClass = characterClass?.name,
        stats =
            CharacterStatsPayload(
                strength = stats.strength,
                dexterity = stats.dexterity,
                constitution = stats.constitution,
                intelligence = stats.intelligence,
                wisdom = stats.wisdom,
                charisma = stats.charisma,
            ),
        loadout =
            CharacterLoadoutPayload(
                characterClass = loadout.characterClass?.name,
                fantasyDescription = loadout.fantasyDescription,
                startingWeapon = loadout.startingWeapon,
                startingAbilities = loadout.startingAbilities,
                inventoryItemIds = loadout.inventoryItemIds,
            ),
        inventory =
            inventory.map { item ->
                InventoryItemPayload(
                    id = item.id,
                    name = item.name,
                    description = item.description,
                )
            },
    )

private fun PlayerCharacterPayload.toDomain() =
    PlayerCharacter(
        id = id,
        name = name,
        characterClass = characterClass?.let(CharacterClass::valueOf),
        stats =
            CharacterStats(
                strength = stats.strength,
                dexterity = stats.dexterity,
                constitution = stats.constitution,
                intelligence = stats.intelligence,
                wisdom = stats.wisdom,
                charisma = stats.charisma,
            ),
        loadout =
            CharacterLoadout(
                characterClass = loadout.characterClass?.let(CharacterClass::valueOf),
                fantasyDescription = loadout.fantasyDescription,
                startingWeapon = loadout.startingWeapon,
                startingAbilities = loadout.startingAbilities,
                inventoryItemIds = loadout.inventoryItemIds,
            ),
        inventory =
            inventory.map { item ->
                InventoryItem(
                    id = item.id,
                    name = item.name,
                    description = item.description,
                )
            },
    )

private fun Scene.toPayload() =
    ScenePayload(
        id = id,
        title = title,
        description = description,
        availableActions = availableActions.map(ActionType::name),
        suggestedTargets = suggestedTargets.map(ActionTarget::toPayload),
    )

private fun ScenePayload.toDomain() =
    Scene(
        id = id,
        title = title,
        description = description,
        availableActions = availableActions.map(ActionType::valueOf),
        suggestedTargets = suggestedTargets.map(ActionTargetPayload::toDomain),
    )

private fun ActionTarget.toPayload() =
    ActionTargetPayload(
        type = type.name,
        id = id,
        displayName = displayName,
    )

private fun ActionTargetPayload.toDomain() =
    ActionTarget(
        type = ActionTargetType.valueOf(type),
        id = id,
        displayName = displayName,
    )

private fun StoryEntry.toPayload() =
    StoryEntryPayload(
        id = id,
        type = type.name,
        text = text,
        action = action?.toPayload(),
        diceResolution = diceResolution?.toPayload(),
    )

private fun StoryEntryPayload.toDomain() =
    StoryEntry(
        id = id,
        type = StoryEntryType.valueOf(type),
        text = text,
        action = action?.toDomain(),
        diceResolution = diceResolution?.toDomain(),
    )

private fun PlayerAction.toPayload() =
    PlayerActionPayload(
        type = type.name,
        rawInput = rawInput,
        target = target?.toPayload(),
        metadata = metadata,
    )

private fun PlayerActionPayload.toDomain() =
    PlayerAction(
        type = ActionType.valueOf(type),
        rawInput = rawInput,
        target = target?.toDomain(),
        metadata = metadata,
    )

private fun DiceRollResult.toPayload() =
    DiceRollResultPayload(
        roll =
            DiceRollPayload(
                diceCount = roll.diceCount,
                sides = roll.sides,
                modifier = roll.modifier,
            ),
        dice = dice.map { die -> DieRollPayload(sides = die.sides, value = die.value) },
        total = total,
    )

private fun DiceRollResultPayload.toDomain() =
    DiceRollResult(
        roll =
            DiceRoll(
                diceCount = roll.diceCount,
                sides = roll.sides,
                modifier = roll.modifier,
            ),
        dice = dice.map { die -> DieRoll(sides = die.sides, value = die.value) },
        total = total,
    )

private fun RecapState.toPayload() =
    RecapStatePayload(
        entries = entries.map { entry -> entry.toPayload() },
        maxEntries = maxEntries,
        currentSceneId = currentSceneId,
        lastUpdatedTurn = lastUpdatedTurn,
        lastUpdatedSceneId = lastUpdatedSceneId,
    )

private fun RecapStatePayload.toDomain() =
    RecapState(
        entries = entries.map(RecapEntryPayload::toDomain),
        maxEntries = maxEntries,
        currentSceneId = currentSceneId,
        lastUpdatedTurn = lastUpdatedTurn,
        lastUpdatedSceneId = lastUpdatedSceneId,
    )

private fun RecapEntry.toPayload() =
    RecapEntryPayload(
        id = id,
        summary = summary,
        importance = importance,
        sourceSceneId = sourceSceneId,
        sourceTurn = sourceTurn,
        tags = tags,
        createdAtTurn = createdAtTurn,
        shouldPromoteToMemory = shouldPromoteToMemory,
    )

private fun RecapEntryPayload.toDomain() =
    RecapEntry(
        id = id,
        summary = summary,
        importance = importance,
        sourceSceneId = sourceSceneId,
        sourceTurn = sourceTurn,
        tags = tags,
        createdAtTurn = createdAtTurn,
        shouldPromoteToMemory = shouldPromoteToMemory,
    )
