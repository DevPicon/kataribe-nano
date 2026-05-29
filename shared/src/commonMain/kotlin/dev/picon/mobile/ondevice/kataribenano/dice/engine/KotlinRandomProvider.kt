package dev.picon.mobile.ondevice.kataribenano.dice.engine

import kotlin.random.Random

class KotlinRandomProvider(
    private val random: Random = Random.Default,
) : RandomProvider {
    override fun nextInt(fromInclusive: Int, untilExclusive: Int): Int {
        return random.nextInt(fromInclusive, untilExclusive)
    }
}
