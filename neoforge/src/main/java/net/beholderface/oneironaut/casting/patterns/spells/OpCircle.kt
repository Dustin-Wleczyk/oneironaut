package net.beholderface.oneironaut.casting.patterns.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getInt
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.misc.MediaConstants
import net.beholderface.oneironaut.Oneironaut
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Prediction
import net.minecraft.world.item.ItemStack

object OpCircle : SpellAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val count = args.getInt(0, argc).coerceIn(1, 64)
        return SpellAction.Result(Conjure(count), count * MediaConstants.DUST_UNIT,
            listOf(ParticleSpray.cloud(env.mishapSprayPos(), 2.0)))
    }

    private data class Conjure(val count: Int) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val player = env.castingEntity as? ServerPlayer ?: return
            val stack = ItemStack(Oneironaut.CIRCLE_ITEM.get(), count)
            if (!player.addItem(stack) && !stack.isEmpty) player.drop(stack, false, Prediction.SERVER_ONLY)
        }
    }
}
