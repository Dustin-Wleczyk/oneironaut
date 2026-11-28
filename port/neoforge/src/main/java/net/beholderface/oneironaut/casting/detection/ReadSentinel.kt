package net.beholderface.oneironaut.casting.detection

import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getPlayer
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.forge.casting.CastingPlayerData
import net.neoforged.neoforge.registries.DeferredRegister

object ReadSentinel : ConstMediaAction {
    override val argc = 2
    override val mediaCost = MediaConstants.DUST_UNIT / 10

    fun register(actions: DeferredRegister<ActionRegistryEntry>) {
        actions.register("readsentinel") { ->
            ActionRegistryEntry(HexPattern.fromAngleString("waeawaeddwwd", HexDir.EAST), this)
        }
    }

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val origin = args.getVec3(0, argc)
        val player = args.getPlayer(env.world, 1, argc)
        env.assertVecInRange(origin)
        val sentinel = CastingPlayerData.getSentinel(player)
        return if (sentinel != null && sentinel.dimension() == env.world.dimension()) {
            listOf(DoubleIota(origin.distanceTo(sentinel.position())))
        } else {
            listOf(NullIota())
        }
    }
}
