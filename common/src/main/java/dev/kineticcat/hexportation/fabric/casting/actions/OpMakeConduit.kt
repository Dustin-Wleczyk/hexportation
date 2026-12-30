package dev.kineticcat.hexportation.fabric.casting.actions

import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getBlockPos
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.misc.MediaConstants
import dev.kineticcat.hexportation.fabric.api.casting.iota.ConduitIota
import net.minecraft.core.Direction

object OpMakeConduit : ConstMediaAction {
    override val argc: Int = 4
    override val mediaCost: Long = MediaConstants.QUENCHED_BLOCK_UNIT * 3
    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val source = args.getBlockPos(0, argc)
        val sourcedirvec = args.getBlockPos(1, argc)
        val sourcedir = Direction.entries.firstOrNull { it.unitVec3i == sourcedirvec }
            ?: throw MishapInvalidIota.ofType(args[1], 2, "direction")
        val sink = args.getBlockPos(2, argc)
        val sinkdirvec = args.getBlockPos(3, argc)
        val sinkdir = Direction.entries.firstOrNull { it.unitVec3i == sinkdirvec }
            ?: throw MishapInvalidIota.ofType(args[3], 0, "direction")

        env.assertPosInRange(source)
        env.assertPosInRange(sink)
        return ConduitIota(source, sourcedir, sink, sinkdir).asActionResult()
    }
}