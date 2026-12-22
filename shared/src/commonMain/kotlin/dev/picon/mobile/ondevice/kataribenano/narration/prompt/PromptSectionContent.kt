package dev.picon.mobile.ondevice.kataribenano.narration.prompt

import dev.picon.mobile.ondevice.kataribenano.character.model.CharacterStat
import dev.picon.mobile.ondevice.kataribenano.character.model.PlayerCharacter
import dev.picon.mobile.ondevice.kataribenano.dice.model.DiceResolution
import dev.picon.mobile.ondevice.kataribenano.memory.model.RetrievedMemory
import dev.picon.mobile.ondevice.kataribenano.narration.model.PromptBuildInput
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionTarget
import dev.picon.mobile.ondevice.kataribenano.story.model.ActionType
import dev.picon.mobile.ondevice.kataribenano.story.model.PlayerAction
import dev.picon.mobile.ondevice.kataribenano.story.model.Scene

internal data class PromptSectionContent(
    val systemRules: String,
    val characterState: String,
    val currentScene: String,
    val playerAction: String,
    val resolvedDiceResultData: String,
    val narrativeIntent: String,
    val engineAuthority: String,
    val narrativePlan: String,
    val shortRecap: String,
    val retrievedLore: String,
    val outputRules: String,
)

internal fun PromptBuildInput.toPromptSectionContent(): PromptSectionContent {
    val resolution = resolution
    return PromptSectionContent(
        systemRules = systemRules.toBulletList(),
        characterState = formatCharacterState(character),
        currentScene = formatScene(resolution.scene),
        playerAction = formatPlayerAction(resolution.action),
        resolvedDiceResultData = formatResolvedDiceResultData(this),
        narrativeIntent =
            if (narrativePlan == null) {
                NarrativeIntentBuilder.build(resolution)
            } else {
                "Plan the order of all required references and the memories " +
                    "relevant to the request. Return no story prose."
            },
        engineAuthority = EngineAuthorityBuilder.build(resolution),
        narrativePlan = narrativePlan.orEmpty(),
        shortRecap = recap.ifBlank { "No recap provided." },
        retrievedLore = formatRetrievedLore(retrievedLore, maxRetrievedLore, narrativePlan != null),
        outputRules =
            (
                outputRules +
                    if (narrativePlan == null) {
                        outputLanguage.narrationInstruction
                    } else {
                        "Human text is rendered in ${outputLanguage.languageTag}; keep every reference ID unchanged."
                    }
            ).toBulletList(),
    )
}

private fun formatCharacterState(character: PlayerCharacter?): String {
    if (character == null) {
        return "No character state provided."
    }

    val inventorySummary =
        character.carriedItems
            .map { it.name }
            .takeIf { it.isNotEmpty() }
            ?.joinToString(separator = ", ")
            ?: "Empty"

    val statsSummary =
        CharacterStat.entries.joinToString(separator = "\n") { stat ->
            val value = character.stats[stat]?.toString() ?: "unknown"
            "- ${stat.displayName}: $value"
        }

    return buildString {
        appendLine("Name: ${character.name}")
        appendLine("Class: ${character.characterClass?.displayName ?: "Unknown"}")
        appendLine("Stats:")
        append(statsSummary)
        appendLine()
        append("Inventory: $inventorySummary")
    }
}

private fun formatScene(scene: Scene?): String {
    if (scene == null) {
        return "No current scene provided."
    }

    val availableActions =
        scene.availableActions
            .takeIf { it.isNotEmpty() }
            ?.joinToString(separator = ", ") { it.displayName }
            ?: "None listed"
    val targets =
        scene.suggestedTargets
            .takeIf { it.isNotEmpty() }
            ?.joinToString(separator = ", ") { target -> formatTarget(target) }
            ?: "None suggested"

    return buildString {
        appendLine("Title: ${scene.title}")
        appendLine("Description: ${scene.description}")
        appendLine("Available actions: $availableActions")
        append("Suggested targets: $targets")
    }
}

private fun formatPlayerAction(action: PlayerAction): String =
    buildString {
        appendLine("Type: ${action.type.displayName}")
        appendLine("Raw input: ${action.rawInput.ifBlank { "No raw player input provided." }}")
        appendLine("Target: ${action.target?.let(::formatTarget) ?: "None"}")
        append(
            "Metadata: ${
                action.metadata.entries
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString(separator = ", ") { (key, value) -> "$key=$value" }
                    ?: "None"
            }",
        )
    }

private fun formatResolvedDiceResultData(input: PromptBuildInput): String {
    val resolution = input.resolution
    val diceResolution = resolution.diceResolution

    return buildString {
        appendLine("Outcome: ${if (resolution.success) "success" else "failure"}")
        appendLine("Mechanical summary: ${resolution.mechanicalSummary.ifBlank { "No mechanical summary provided." }}")
        resolution.learnedDialogueFact?.let { appendLine("Learned dialogue fact: ${it.statement}") }
        resolution.grantedItem?.let { appendLine("Item granted by the game: ${it.name}") }
        resolution.destinationScene?.let { appendLine("Destination reached: ${it.title}. ${it.description}") }
        appendLine("Difficulty class: ${resolution.difficultyClass?.toString() ?: "None"}")
        append(formatDiceResolution(diceResolution))
    }
}

private fun formatDiceResolution(diceResolution: DiceResolution?): String {
    if (diceResolution == null) {
        return "Dice data: No dice resolution provided."
    }

    val diceRolls =
        diceResolution.dice
            .joinToString(separator = ", ") { dieRoll -> "d${dieRoll.sides}=${dieRoll.value}" }

    return buildString {
        appendLine("Dice data:")
        appendLine("- Roll: ${diceResolution.roll.toNotation()}")
        appendLine("- Individual dice: $diceRolls")
        append("- Total: ${diceResolution.total}")
    }
}

private fun formatTarget(target: ActionTarget): String {
    val type =
        target.type.name
            .lowercase()
            .replace('_', ' ')
    return "${target.displayName} ($type)"
}

private fun formatRetrievedLore(
    retrievedLore: List<RetrievedMemory>,
    maxEntries: Int,
    referenced: Boolean,
): String {
    if (retrievedLore.isEmpty()) return ""
    return retrievedLore
        .sortedByDescending { it.relevanceScore }
        .take(maxEntries)
        .mapIndexed { index, hit -> if (referenced) "- [l$index] ${hit.entry.content}" else "- ${hit.entry.content}" }
        .joinToString(separator = "\n")
}

private fun List<String>.toBulletList(): String = joinToString(separator = "\n") { "- $it" }

private fun ActionType.displayName(): String =
    name
        .lowercase()
        .split("_")
        .joinToString(separator = " ") { part -> part.replaceFirstChar { it.titlecase() } }

private val ActionType.displayName: String
    get() = displayName()

private val CharacterStat.displayName: String
    get() = name.lowercase().replaceFirstChar { it.titlecase() }

private fun dev.picon.mobile.ondevice.kataribenano.dice.model.DiceRoll.toNotation(): String {
    val modifierSuffix =
        when {
            modifier > 0 -> "+$modifier"
            modifier < 0 -> modifier.toString()
            else -> ""
        }
    return "${diceCount}d$sides$modifierSuffix"
}
