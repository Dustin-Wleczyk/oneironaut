package net.beholderface.oneironaut.item

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.misc.MediaConstants
import net.beholderface.oneironaut.Oneironaut
import net.beholderface.oneironaut.block.MonkfruitBush
import net.beholderface.oneironaut.casting.MindRender
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.stats.Stats
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.food.FoodProperties
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.Rarity
import net.minecraft.world.item.component.Consumables
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockBehaviour
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

object Monkfruit {
    private val blocks = DeferredRegister.createBlocks(Oneironaut.MOD_ID)
    private val items = DeferredRegister.createItems(Oneironaut.MOD_ID)
    private val effects = DeferredRegister.create(Registries.MOB_EFFECT, Oneironaut.MOD_ID)
    private val rumination = effects.register("rumination", ::Rumination)

    @JvmField val BUSH = blocks.registerBlock("monkfruit_bush", ::MonkfruitBush, Supplier {
        BlockBehaviour.Properties.ofFullCopy(Blocks.SWEET_BERRY_BUSH)
    })
    @JvmField val FRUIT = items.registerItem<BlockItem>("monkfruit", ::RawFruit, Supplier {
        Item.Properties().food(FoodProperties.Builder().nutrition(4).saturationModifier(0.6f).alwaysEdible().build(),
            Consumables.defaultFood().consumeSeconds(0.8f).build())
    })
    @JvmField val THORNS = items.registerItem<Item>("rending_thorns", ::Thorns, Supplier { Item.Properties().rarity(Rarity.UNCOMMON) })

    init {
        items.registerItem("monkfruit_cooked", { properties -> PreparedFruit(properties, 80, 0) }, Supplier {
            Item.Properties().food(FoodProperties.Builder().nutrition(6).saturationModifier(0.8f).alwaysEdible().build())
        })
        items.registerItem("hexjam", { properties -> PreparedFruit(properties, 100, 2) }, Supplier {
            Item.Properties().food(FoodProperties.Builder().nutrition(6).saturationModifier(1f).alwaysEdible().build())
                .usingConvertsTo(Items.GLASS_BOTTLE)
        })
        items.registerItem("mind_scalpel", ::MindScalpel, Supplier { Item.Properties().stacksTo(1).rarity(Rarity.RARE) })
    }

    fun register(bus: IEventBus) {
        blocks.register(bus)
        items.register(bus)
        effects.register(bus)
    }

    private class RawFruit(properties: Properties) : BlockItem(BUSH.get(), properties) {
        override fun finishUsingItem(stack: ItemStack, world: Level, consumer: LivingEntity): ItemStack {
            val remainder = super.finishUsingItem(stack, world, consumer)
            if (consumer is ServerPlayer && world is ServerLevel) applyRumination(consumer, 100, 0)
            return remainder
        }
    }

    private class PreparedFruit(properties: Properties, val duration: Int, val amplifier: Int) : Item(properties) {
        override fun finishUsingItem(stack: ItemStack, world: Level, consumer: LivingEntity): ItemStack {
            val remainder = super.finishUsingItem(stack, world, consumer)
            if (consumer is ServerPlayer && world is ServerLevel) applyRumination(consumer, duration, amplifier)
            return remainder
        }
    }

    private class Thorns(properties: Properties) : Item(properties) {
        override fun use(world: Level, user: Player, hand: InteractionHand): InteractionResult {
            if (world is ServerLevel && user is ServerPlayer) {
                MindRender.applyMindDamage(world, null, user, 2, false)
                user.hurtServer(world, user.damageSources().sweetBerryBush(), 0.001f)
                user.cooldowns.addCooldown(user.getItemInHand(hand), 10)
                user.awardStat(Stats.ITEM_USED.get(this))
                world.server.advancements.get(Oneironaut.id("prick_self"))?.let {
                    user.advancements.award(it, "grant")
                }
            }
            return InteractionResult.SUCCESS
        }
    }

    private fun applyRumination(player: ServerPlayer, duration: Int, amplifier: Int) {
        val old = player.getEffect(rumination)
        val remaining = if (old == null) 0 else if (old.isInfiniteDuration) -1 else {
            (old.duration * ((1.0 + old.amplifier / 4.0) / (1.0 + amplifier / 4.0))).toInt()
        }
        if (old != null) player.removeEffect(rumination)
        val total = if (remaining < 0) -1 else (remaining.toLong() + duration).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        player.addEffect(MobEffectInstance(rumination, total, amplifier, false, false, true))
    }

    private class Rumination : MobEffect(MobEffectCategory.BENEFICIAL, 0xa1b25e) {
        override fun shouldApplyEffectTickThisTick(duration: Int, amplifier: Int) = duration % 20 == 0

        override fun applyEffectTick(world: ServerLevel, entity: LivingEntity, amplifier: Int): Boolean {
            if (entity !is ServerPlayer) return true
            val items = entity.inventory.nonEquipmentItems + entity.offhandItem +
                    EquipmentSlot.values().filter { it.isArmor }.map(entity::getItemBySlot)
            val holders = items.filterNot(ItemStack::isEmpty).mapNotNull { HexAPI.instance().findMediaHolder(it) }
                .filter { it.canRecharge() && it.insertMedia(-1, true) > 0 }
            if (holders.isEmpty()) return true
            val released = (world.random.nextGaussian() + 1).coerceIn(0.0, 2.0) + 1
            val each = (released * (1 + amplifier / 4.0) * MediaConstants.DUST_UNIT / holders.size).toLong()
            holders.forEach { it.insertMedia(each, false) }
            return true
        }
    }
}
