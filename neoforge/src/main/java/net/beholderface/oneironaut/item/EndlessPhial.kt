package net.beholderface.oneironaut.item

import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.common.items.magic.ItemMediaHolder
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import java.util.function.Consumer
import kotlin.math.log

class EndlessPhial(properties: Properties) : ItemMediaHolder(properties) {
    private val carriers = WeakHashMap<ItemStack, WeakReference<ServerPlayer>>()

    override fun inventoryTick(stack: ItemStack, level: ServerLevel, entity: Entity, slot: EquipmentSlot?) {
        if (entity is ServerPlayer) synchronized(carriers) { carriers[stack] = WeakReference(entity) }
    }

    override fun getMedia(stack: ItemStack): Long {
        val carrier = synchronized(carriers) { carriers[stack]?.get() } ?: return 0
        if (!carrier.level().server.isSameThread || carrier.isRemoved) return 0
        val inventory = carrier.inventory.nonEquipmentItems + carrier.offhandItem
        if (inventory.none { it === stack }) return 0
        val count = inventory.count { it.`is`(this) }
        val single = MediaConstants.DUST_UNIT / 10
        if (count <= 1) return single
        val base = if (count <= 36) 6.0 else 12.0
        return ((log(count.toDouble(), base) + 0.75) * single / count).toLong()
    }

    override fun getMaxMedia(stack: ItemStack) = getMedia(stack)
    override fun setMedia(stack: ItemStack, media: Long) = Unit
    override fun canProvideMedia(stack: ItemStack) = true
    override fun canRecharge(stack: ItemStack) = false
    override fun getConsumptionPriority(stack: ItemStack) = 10_000
    override fun isBarVisible(stack: ItemStack) = false
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay,
                                 tooltip: Consumer<Component>, flag: TooltipFlag) = Unit
}
