package net.beholderface.oneironaut.casting

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getEntity
import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.pigment.FrozenPigment
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.common.lib.HexDamageTypes
import at.petrak.hexcasting.forge.casting.BrainsweepData
import com.mojang.serialization.MapCodec
import net.beholderface.oneironaut.Oneironaut
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.TagKey
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.EnchantedItemInUse
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.WeakHashMap

object MindRender : SpellAction {
    private val mindRender = ResourceKey.create(Registries.ENCHANTMENT, Oneironaut.id("overcast_damage"))
    private val effectTypes = DeferredRegister.create(Registries.ENCHANTMENT_ENTITY_EFFECT_TYPE, Oneironaut.MOD_ID)
    private val autoSpare = TagKey.create(Registries.ENTITY_TYPE, Oneironaut.id("render_autospare"))
    private val flayBlacklist = TagKey.create(Registries.ENTITY_TYPE, Oneironaut.id("render_flay_blacklist"))
    private val flayWhitelist = TagKey.create(Registries.ENTITY_TYPE, Oneironaut.id("render_flay_whitelist"))

    override val argc = 1

    fun register(bus: IEventBus, actions: DeferredRegister<ActionRegistryEntry>) {
        effectTypes.register("mind_render") { -> RenderStrike.CODEC }
        effectTypes.register(bus)
        actions.register("applymindrender") { ->
            ActionRegistryEntry(HexPattern.fromAngleString(
                "qweqadeqadeqadqqqwdaqedaqedaqeqaqdwawdwawdwaqawdwawdwawddwwwwwqdeddw", HexDir.EAST), this)
        }
    }

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val target = args.getEntity(env.world, 0, argc)
        env.assertEntityInRange(target)
        val current = stack(target) ?: throw MishapInvalidIota.ofType(args[0], 0, "entity.item")
        val enchantments = env.world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
        val sharpness = enchantments.getOrThrow(Enchantments.SHARPNESS)
        val level = EnchantmentHelper.getEnchantmentsForCrafting(current).getLevel(sharpness)
        if (level <= 0) throw MissingSharpness(current.hoverName, sharpness.value().description())
        val cost = level.toLong() * level * MediaConstants.CRYSTAL_UNIT * if (current.`is`(Items.ENCHANTED_BOOK)) 15 else 10
        val prepared = current.copy()
        val replacement = enchantments.getOrThrow(mindRender)
        EnchantmentHelper.updateEnchantments(prepared) { enchants ->
            enchants.removeIf { candidate -> !Enchantment.areCompatible(candidate, replacement) }
            enchants.set(replacement, level)
        }
        return SpellAction.Result(Enchant(target, current.copy(), prepared), cost,
            listOf(ParticleSpray.cloud(target.position(), 2.0)))
    }

    private fun stack(entity: Entity): ItemStack? = when (entity) {
        is ItemEntity -> entity.item
        is ItemFrame -> entity.item.takeUnless(ItemStack::isEmpty)
        else -> null
    }

    private data class Enchant(val target: Entity, val before: ItemStack, val after: ItemStack) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (target.isRemoved || target.level() !== env.world) return
            val current = stack(target) ?: return
            if (!ItemStack.matches(current, before)) return
            when (target) {
                is ItemEntity -> target.item = after.copy()
                is ItemFrame -> target.setItem(after.copy(), false)
            }
        }
    }

    private class MissingSharpness(val item: Component, val enchantment: Component) : Mishap() {
        override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.PURPLE)
        override fun particleSpray(env: CastingEnvironment) = ParticleSpray.burst(env.mishapSprayPos(), 1.0)
        override fun errorMessage(env: CastingEnvironment, errorCtx: Context) = error("oneironaut:missingenchant", item, enchantment)
        override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>): TreeList<Iota> {
            (env.castingEntity as? ServerPlayer)?.giveExperienceLevels(-3)
            return stack.appended(GarbageIota())
        }
    }

    private val cooldowns = WeakHashMap<LivingEntity, Long>()

    @JvmStatic
    fun applyMindDamage(world: ServerLevel, user: LivingEntity?, target: LivingEntity, level: Int, spare: Boolean) {
        val tick = world.server.overworld().gameTime
        if (user != null) {
            if (tick - (cooldowns[user] ?: 0L) <= 12) return
            cooldowns[user] = tick
        }
        val source = target.damageSources().source(HexDamageTypes.OVERCAST)
        if (!target.isAlive || target.isInvulnerableTo(world, source)
            || (target is Player && (target.isCreative || target.isSpectator))
            || (target is Mob && BrainsweepData.isBrainswept(target))) return
        val remaining = target.health - level / 2f
        val targetType = target.type.builtInRegistryHolder()
        when {
            remaining > 0 -> target.health = remaining
            spare || targetType.`is`(autoSpare) -> target.health = 0.1f
            else -> {
                target.hurtServer(world, source, Float.MAX_VALUE)
                if (target.isAlive) target.kill(world)
            }
        }
        if (target is Mob && target.isAlive && target.health <= 1f
            && (target.maxHealth <= 100f || targetType.`is`(flayWhitelist)) && !targetType.`is`(flayBlacklist)) {
            BrainsweepData.setBrainswept(target)
            val pigment = if (user is ServerPlayer) HexAPI.instance().getPigment(user) else FrozenPigment.DEFAULT.get()
            ParticleSpray(target.position(), Vec3(0.0, 0.1, 0.0), 0.1, 0.025, 64).sprayParticles(world, pigment)
            world.playSound(null, target.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE,
                if (user is ServerPlayer) SoundSource.PLAYERS else SoundSource.BLOCKS,
                if (user is ServerPlayer) 1f else 0.5f, 1f)
        }
    }

    private object RenderStrike : EnchantmentEntityEffect {
        val CODEC: MapCodec<RenderStrike> = MapCodec.unit(this)

        override fun codec(): MapCodec<out EnchantmentEntityEffect> = CODEC

        override fun apply(world: ServerLevel, level: Int, weapon: EnchantedItemInUse, target: Entity, pos: Vec3) {
            if (target is LivingEntity) applyMindDamage(world, weapon.owner(), target, level, false)
        }
    }
}
