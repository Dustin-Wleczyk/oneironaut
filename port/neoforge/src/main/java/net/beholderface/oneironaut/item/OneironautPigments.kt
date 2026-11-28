package net.beholderface.oneironaut.item

import at.petrak.hexcasting.api.addldata.ADPigment
import at.petrak.hexcasting.api.item.PigmentItem
import at.petrak.hexcasting.api.pigment.ColorProvider
import net.beholderface.oneironaut.Oneironaut
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.UUID
import java.util.function.DoubleSupplier

object OneironautPigments {
    private val items = DeferredRegister.createItems(Oneironaut.MOD_ID)
    private val physicalGradient = Vec3(0.1, 0.1, 0.1)
    private val skyGradient = Vec3(1.0, 1.0, 1.0)
    @Volatile private var clockPhase = DoubleSupplier { 12000.0 }

    init {
        register("noosphere", intArrayOf(0x7a00c1, 0x46006f, 0x120049, 0x3200cb, 0x6724dd))
        register("flame", intArrayOf(0xff0000, 0xff4600, 0xff8400, 0xffb300, 0x003994,
            0xff0000, 0xff4600, 0xff8400, 0xffb300, 0x003994, 0xffffff))
        register("frenzyflame", intArrayOf(0xffd900, 0xff8f00, 0xff7c00, 0xff5500, 0xffb300, 0xff7c00))
        register("echo", intArrayOf(0x034150, 0x0a5060, 0x034150, 0x0a5060, 0x009295, 0x29dfeb))
        val sky = intArrayOf(0x080085, 0xff4c00, 0x8bd4ff, 0x8bd4ff, 0x8bd4ff, 0xce3d00, 0x080085, 0x090092)
        items.registerItem("pigment_clock", { properties ->
            PaletteItem(properties, object : ColorProvider() {
                override fun getRawColor(time: Float, position: Vec3) =
                    ADPigment.morphBetweenColors(sky, skyGradient, clockPhase.asDouble.toFloat(), Vec3.ZERO)
            })
        })
    }

    fun register(bus: IEventBus) = items.register(bus)

    @JvmStatic
    fun setClockPhase(source: DoubleSupplier) {
        clockPhase = source
    }

    private fun register(name: String, palette: IntArray) {
        items.registerItem("pigment_$name", { properties ->
            PaletteItem(properties, object : ColorProvider() {
                override fun getRawColor(time: Float, position: Vec3) =
                    ADPigment.morphBetweenColors(palette, physicalGradient, time / 400f, position)
            })
        })
    }

    private class PaletteItem(properties: Properties, val provider: ColorProvider) : Item(properties), PigmentItem {
        override fun provideColor(stack: ItemStack, owner: UUID) = provider
    }
}
