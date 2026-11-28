package dev.kineticcat.hexportation.fabric.casting.actions

import at.petrak.hexcasting.api.casting.*
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import dev.kineticcat.hexportation.fabric.api.Storage
import dev.kineticcat.hexportation.fabric.api.add
import dev.kineticcat.hexportation.fabric.api.asVec3
import dev.kineticcat.hexportation.fabric.api.checkAmbit
import dev.kineticcat.hexportation.fabric.api.getConduit
import net.minecraft.world.phys.Vec3



object OpSendThing : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val conduit = args.getConduit(0, argc)
        val amt = args.getPositiveInt(1, argc).toLong()

        conduit.checkAmbit(env)
        val storage = Storage(conduit, env.world, Storage.Access.CLOSED)
        storage.mode ?: throw MishapInvalidIota.ofType(args[0], 1, "invalid_conduit")
        return SpellAction.Result(
                Spell(storage, amt),
                if (env is CircleCastEnv) 0 else storage.cost(amt),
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

    private data class Spell(var storage: Storage, var amt: Long) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            storage.move(amt)
        }
    }
}
