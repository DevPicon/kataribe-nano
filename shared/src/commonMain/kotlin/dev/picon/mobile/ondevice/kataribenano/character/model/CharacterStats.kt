package dev.picon.mobile.ondevice.kataribenano.character.model

data class CharacterStats(
    val strength: Int? = null,
    val dexterity: Int? = null,
    val constitution: Int? = null,
    val intelligence: Int? = null,
    val wisdom: Int? = null,
    val charisma: Int? = null,
) {
    val values: Map<CharacterStat, Int>
        get() = buildMap {
            strength?.let { put(CharacterStat.STRENGTH, it) }
            dexterity?.let { put(CharacterStat.DEXTERITY, it) }
            constitution?.let { put(CharacterStat.CONSTITUTION, it) }
            intelligence?.let { put(CharacterStat.INTELLIGENCE, it) }
            wisdom?.let { put(CharacterStat.WISDOM, it) }
            charisma?.let { put(CharacterStat.CHARISMA, it) }
        }

    fun isComplete(): Boolean = values.keys == CharacterStat.entries.toSet()

    operator fun get(stat: CharacterStat): Int? = values[stat]

    companion object {
        fun fromValues(values: Map<CharacterStat, Int>): CharacterStats = CharacterStats(
            strength = values[CharacterStat.STRENGTH],
            dexterity = values[CharacterStat.DEXTERITY],
            constitution = values[CharacterStat.CONSTITUTION],
            intelligence = values[CharacterStat.INTELLIGENCE],
            wisdom = values[CharacterStat.WISDOM],
            charisma = values[CharacterStat.CHARISMA],
        )
    }
}
