package dev.kineticcat.hexportation.fabric.casting.actions

import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import dev.kineticcat.hexportation.fabric.api.Storage
import dev.kineticcat.hexportation.fabric.api.checkAmbit
import dev.kineticcat.hexportation.fabric.api.getConduit

class OpGetInvData(val sink: Boolean = false) : ConstMediaAction {
    override val argc = 1
    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val conduit = args.getConduit(0)
        conduit.checkAmbit(env)
        val storage = Storage(conduit, env.world, Storage.Access.CLOSED)
        return if (storage.mode == null) listOf() else listOf(ListIota(storage.inspect(sink).map { it as Iota }))
    }
}
