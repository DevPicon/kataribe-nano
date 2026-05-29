package dev.picon.mobile.ondevice.kataribenano.dice.engine

interface RandomProvider {
    fun nextInt(fromInclusive: Int, untilExclusive: Int): Int
}
