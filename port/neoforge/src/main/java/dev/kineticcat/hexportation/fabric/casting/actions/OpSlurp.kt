package dev.kineticcat.hexportation.fabric.casting.actions

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import dev.kineticcat.hexportation.fabric.api.*
import net.minecraft.world.phys.Vec3

object OpSlurp : SpellAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val conduit = args.getConduit(0)
        conduit.checkAmbit(env)
        val storage = Storage(conduit, env.world, Storage.Access.OPEN_SOURCE)
        storage.mode ?: throw MishapInvalidIota.ofType(args[0], 0, "invalid_conduit")
        if (storage.mode == Storage.Modes.FLUID) env.assertPosInRangeForEditing(conduit.source)
        return SpellAction.Result(
            Spell(storage),
            if (env is CircleCastEnv) 0 else storage.openCost(true),
            listOf(
                ParticleSpray.burst(Vec3.atCenterOf(conduit.source), 0.1, 20),
                ParticleSpray(
                    Vec3.atCenterOf(conduit.sink).add(conduit.sinkDir.unitVec3i),
                    conduit.sinkDir.unitVec3i.asVec3().scale(-0.8),
                    0.1, 0.3, 20
                )
            )

        )
    }

    private data class Spell(val storage: Storage) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            storage.slurp()
        }

    }
}