package dev.kineticcat.hexportation.fabric.api

import at.petrak.hexcasting.api.misc.MediaConstants
import kotlin.math.log

object TransferCosts {
    fun items(count: Long): Long =
        ((if (count < 64) count.toDouble() else log(count.toDouble(), 1.06714)) * MediaConstants.DUST_UNIT).toLong()

    fun fluid(count: Long, dropletsPerIngot: Int): Long = items(count / dropletsPerIngot)
    fun energy(count: Long): Long = items(count / 1000)
}
