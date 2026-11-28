package net.beholderface.oneironaut.item

import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.pigment.FrozenPigment
import at.petrak.hexcasting.common.items.magic.ItemPackagedHex
import at.petrak.hexcasting.common.lib.HexDataComponents
import net.minecraft.network.chat.Component
import net.minecraft.util.Util
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import java.awt.Color
import java.util.function.Consumer

class BottomlessTrinket(properties: Properties) : ItemPackagedHex(properties) {
    override fun getMedia(stack: ItemStack) = MediaConstants.DUST_UNIT / 10
    override fun getMaxMedia(stack: ItemStack) = Long.MAX_VALUE
    override fun setMedia(stack: ItemStack, media: Long) = Unit
    override fun insertMedia(stack: ItemStack, amount: Long, simulate: Boolean) = 0L
    override fun canRecharge(stack: ItemStack) = false
    override fun canDrawMediaFromInventory(stack: ItemStack) = false
    override fun breakAfterDepletion() = false
    override fun cooldown() = 5
    override fun isBarVisible(stack: ItemStack) = hasHex(stack)
    override fun getBarWidth(stack: ItemStack) = 13
    override fun getBarColor(stack: ItemStack) = Color.HSBtoRGB((Util.getMillis() % 5000) / 5000f, 1f, 1f)

    override fun writeHex(stack: ItemStack, program: List<Iota>, pigment: FrozenPigment?, media: Long) {
        stack.set(HexDataComponents.HEX_HOLDER_PATTERNS.get(), program.toList())
        stack.set(HexDataComponents.PIGMENT.get(), pigment)
    }

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay,
                                 tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(Component.translatable("hexcasting.tooltip.media_amount.advanced",
            Component.literal("0.1"), Component.literal("0%"), Component.literal("∞")))
    }
}
