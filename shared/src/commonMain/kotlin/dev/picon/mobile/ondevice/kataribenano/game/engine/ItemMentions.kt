package dev.picon.mobile.ondevice.kataribenano.game.engine

import dev.picon.mobile.ondevice.kataribenano.character.model.InventoryItem
import dev.picon.mobile.ondevice.kataribenano.character.model.StartingItems

/** Finds item names in player text by whole words. It recognizes names, never meaning. */
internal object ItemMentions {
    private val determiners = setOf("the", "my", "a", "an", "use", "with", "any")

    /** Every item the game defines. Only used to recognize a name the player wrote in full. */
    private val known: List<InventoryItem> by lazy {
        (StartingItems.all + VaultRoute.items + ArchiveCaravanChoice.items + NorthWeighstation.items)
            .distinctBy { it.id }
    }

    /** Items from [carried] mentioned in [text], in the order the player wrote them. */
    fun carriedIn(
        text: String,
        carried: List<InventoryItem>,
    ): List<InventoryItem> {
        val words = words(text)
        return carried
            .map { it to (fullName(words, it) ?: shortName(words, it)) }
            .mapNotNull { (item, position) -> position?.let { item to it } }
            .sortedBy { it.second }
            .map { it.first }
    }

    /** The item the player means: the first name written in full, otherwise a carried item's short name. */
    fun primary(
        text: String,
        carried: List<InventoryItem>,
    ): InventoryItem? {
        val words = words(text)
        return (carried + known)
            .distinctBy { it.id }
            .mapNotNull { item -> fullName(words, item)?.let { item to it } }
            .minByOrNull { it.second }
            ?.first ?: carriedIn(text, carried).firstOrNull()
    }

    private fun fullName(
        words: List<String>,
        item: InventoryItem,
    ): Int? {
        val name = words(item.name)
        if (name.isEmpty()) return null
        return (0..words.size - name.size).firstOrNull { words.subList(it, it + name.size) == name }
    }

    /** "The key" may mean the brass key; "the silver key" names something else. */
    private fun shortName(
        words: List<String>,
        item: InventoryItem,
    ): Int? {
        val noun = words(item.name).takeIf { it.size > 1 }?.last() ?: return null
        return words.indices.firstOrNull { it > 0 && words[it] == noun && words[it - 1] in determiners }
    }

    private fun words(text: String): List<String> =
        text
            .lowercase()
            .replace(Regex("['’]"), "")
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() }
            .map { if (it.length > 3) it.removeSuffix("s") else it }
}
