package dev.kineticcat.hexportation.fabric.casting.actions

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import dev.kineticcat.hexportation.fabric.api.Storage
import dev.kineticcat.hexportation.fabric.api.add
import dev.kineticcat.hexportation.fabric.api.asVec3
import dev.kineticcat.hexportation.fabric.api.checkAmbit
import dev.kineticcat.hexportation.fabric.api.getConduit
import net.minecraft.world.phys.Vec3

object OpSendThingFiltered : SpellAction{
    override val argc: Int = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val conduit = args.getConduit(0, argc)
        val list = args.getList(1, argc)
        if (list.isEmpty() || !list.all { iota ->
                iota is DoubleIota && iota.double.isFinite() && iota.double >= 0
                    && iota.double <= Int.MAX_VALUE && DoubleIota.tolerates(iota.double % 1, 0.0)
            }) {
            throw MishapInvalidIota.ofType(args[1], 0, "non_int_list")
        }
        val amounts = list.map { iota -> (iota as DoubleIota).double.toLong() }
        conduit.checkAmbit(env)
        val storage = Storage(conduit, env.world, Storage.Access.CLOSED)
        storage.mode ?: throw MishapInvalidIota.ofType(args[0], 1, "invalid_conduit")
        return SpellAction.Result(
                Spell(storage, amounts),
                if (env is CircleCastEnv) 0 else amounts.first() + amounts.drop(1).sumOf(storage::cost),
                listOf(
                        ParticleSpray(
                                Vec3.atCenterOf(conduit.source).add(conduit.sourceDir.unitVec3i.asVec3().scale(.5)),
                                conduit.sourceDir.unitVec3i.asVec3().scale(0.8),
                                0.1, 0.3, 20
                        ),
                        ParticleSpray(
                                Vec3.atCenterOf(conduit.sink).add(conduit.sinkDir.unitVec3i),
                                conduit.sinkDir.unitVec3i.asVec3().scale(-0.8),
                                0.1, 0.3, 20
                        )
                )
        )
    }

    private data class Spell(var storage: Storage, var amounts: List<Long>) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            storage.moveFiltered(amounts)
        }
    }
}
