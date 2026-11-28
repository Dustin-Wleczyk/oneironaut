package net.beholderface.oneironaut.casting.patterns.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadOffhandItem
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName
import at.petrak.hexcasting.api.misc.MediaConstants
import net.beholderface.oneironaut.Oneironaut
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack

internal object OpWriteBottomlessTrinket : SpellAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val program = args.getList(0, argc).toList()
        val trinket = Oneironaut.BOTTOMLESS_TRINKET.get()
        fun isBlank(stack: ItemStack) = stack.`is`(trinket) && !trinket.hasHex(stack)
        val (stack) = env.getHeldItemToOperateOn(::isBlank)
            ?: throw MishapBadOffhandItem(ItemStack.EMPTY, Component.translatable(trinket.descriptionId))
        MishapOthersName.getTrueNameMishapFromArgs(env.world, program, env.castingEntity as? ServerPlayer)?.let { throw it }
        val inscription = object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
                if (isBlank(stack)) trinket.writeHex(stack, program, env.pigment, trinket.getMedia(stack))
            }
        }
        return SpellAction.Result(inscription, 10 * MediaConstants.CRYSTAL_UNIT,
            listOf(ParticleSpray.burst(env.mishapSprayPos(), 0.5)))
    }
}
