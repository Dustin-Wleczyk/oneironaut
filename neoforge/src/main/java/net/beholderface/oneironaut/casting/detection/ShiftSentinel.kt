package net.beholderface.oneironaut.casting.detection

import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.casting.mishaps.MishapLocationInWrongDimension
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.mod.HexConfig
import at.petrak.hexcasting.api.player.Sentinel
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.forge.casting.CastingPlayerData
import net.beholderface.oneironaut.block.NoosphereGateway
import net.beholderface.oneironaut.casting.iotatypes.DimIota
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.DyeColor
import net.neoforged.neoforge.registries.DeferredRegister

object ShiftSentinel : SpellAction {
    override val argc = 1

    fun register(actions: DeferredRegister<ActionRegistryEntry>) {
        actions.register("shiftsentinel") { ->
            ActionRegistryEntry(HexPattern.fromAngleString("wwaeawwaeqqwqwqwqwqwq", HexDir.EAST), this)
        }
    }

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val caster = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        val server = env.world.server
        val target = args[0]
        val destination = (when (target) {
            is NullIota -> server.getLevel(NoosphereGateway.NOOSPHERE)
            is DimIota -> target.toWorld(server)
            else -> null
        }) ?: throw MishapInvalidIota.ofType(target, 0, "oneironaut:imprint")
        if (!HexConfig.server().canTeleportInThisDimension(destination.dimension())) {
            throw MishapLocationInWrongDimension(destination.dimension().identifier())
        }
        val current = CastingPlayerData.getSentinel(caster) ?: throw NoSentinel()
        val source = server.getLevel(current.dimension())
            ?: throw MishapLocationInWrongDimension(current.dimension().identifier())
        val shifted = if (source == destination) current else {
            val scale = source.dimensionType().coordinateScale() / destination.dimensionType().coordinateScale()
            val pos = current.position()
            val y = pos.y.coerceIn(destination.minY.toDouble(), (destination.maxY - 1).toDouble())
            val bounded = destination.worldBorder.clampVec3ToBound(pos.x * scale, y, pos.z * scale)
            Sentinel(current.extendsRange(), bounded, destination.dimension())
        }
        return SpellAction.Result(Shift(caster, current, shifted), MediaConstants.SHARD_UNIT, emptyList())
    }

    private data class Shift(val caster: ServerPlayer, val current: Sentinel, val shifted: Sentinel) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (current != shifted && CastingPlayerData.getSentinel(caster) == current) {
                CastingPlayerData.setSentinel(caster, shifted)
            }
        }
    }

    private class NoSentinel : Mishap() {
        override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.BLUE)
        override fun particleSpray(env: CastingEnvironment) = ParticleSpray.burst(env.mishapSprayPos(), 1.0)
        override fun errorMessage(env: CastingEnvironment, errorCtx: Context) = error("oneironaut:nosentinel")
        override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>) =
            stack.appended(GarbageIota())
    }
}
