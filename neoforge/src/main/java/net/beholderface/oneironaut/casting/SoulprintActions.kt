package net.beholderface.oneironaut.casting

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv
import at.petrak.hexcasting.api.casting.iota.BooleanIota
import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.mishaps.MishapBadOffhandItem
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.utils.TreeList
import net.beholderface.oneironaut.Oneironaut
import net.beholderface.oneironaut.casting.iotatypes.SoulprintIota
import net.minecraft.core.UUIDUtil
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.UUID

internal object SoulprintActions {
    private const val LEGACY_SIGNATURE = "soulprint_signature"
    private val components = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Oneironaut.MOD_ID)
    private val signature = components.register(LEGACY_SIGNATURE) { ->
        DataComponentType.builder<UUID>().persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build()
    }

    fun register(bus: IEventBus) = components.register(bus)

    private fun legacy(stack: ItemStack) = stack.get(DataComponents.CUSTOM_DATA)?.copyTag()?.read(LEGACY_SIGNATURE, UUIDUtil.CODEC)
        ?.orElse(null)

    private fun signature(stack: ItemStack) = stack.get(signature.get()) ?: legacy(stack)

    private fun staffCaster(env: CastingEnvironment, action: String): ServerPlayer {
        val player = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        if (env !is StaffCastEnv) throw NeedsStaff(action)
        return player
    }

    fun imprint(env: CastingEnvironment): List<Iota> {
        val player = staffCaster(env, "getsoulprint")
        return listOf(SoulprintIota(player.uuid, player.name.string))
    }

    fun compare(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val owner = (args[0] as? SoulprintIota)?.entity ?: throw MishapInvalidIota.ofType(args[0], 0, "oneironaut:soulprint")
        return listOf(BooleanIota(signature(held(env)) == owner))
    }

    private fun held(env: CastingEnvironment) =
        env.getHeldItemToOperateOn { !it.isEmpty }?.stack() ?: throw MishapBadOffhandItem.of(null, "no_item.offhand")

    val sign: SpellAction = object : SpellAction {
        override val argc = 0

        override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
            val owner = staffCaster(env, "signitem").uuid
            val stack = held(env)
            return SpellAction.Result(Sign(stack, owner), MediaConstants.DUST_UNIT, emptyList())
        }
    }

    private data class Sign(val stack: ItemStack, val owner: UUID) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val current = signature(stack)
            if (stack.get(DataComponents.CUSTOM_DATA)?.contains(LEGACY_SIGNATURE) == true) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack) { it.remove(LEGACY_SIGNATURE) }
            }
            if (current == owner) stack.remove(signature.get()) else stack.set(signature.get(), owner)
        }
    }

    private class NeedsStaff(val action: String) : Mishap() {
        override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.PURPLE)
        override fun particleSpray(env: CastingEnvironment) = ParticleSpray.burst(env.mishapSprayPos(), 1.0)
        override fun errorMessage(env: CastingEnvironment, errorCtx: Context) =
            error("oneironaut:nostaff", Component.translatable("hexcasting.action.oneironaut:$action"))

        override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>): TreeList<Iota> {
            env.mishapEnvironment.dropHeldItems()
            return stack.appended(GarbageIota())
        }
    }
}
