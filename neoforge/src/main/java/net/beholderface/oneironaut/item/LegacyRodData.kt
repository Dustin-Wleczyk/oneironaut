package net.beholderface.oneironaut.item

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.pigment.FrozenPigment
import at.petrak.hexcasting.common.lib.HexDataComponents
import com.mojang.serialization.Dynamic
import net.beholderface.oneironaut.casting.LegacyIotaReader
import net.minecraft.SharedConstants
import net.minecraft.core.UUIDUtil
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.Tag
import net.minecraft.resources.RegistryOps
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.datafix.DataFixers
import net.minecraft.util.datafix.fixes.References
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData

internal object LegacyRodData {
    private const val PROGRAM = "patterns"
    private const val PIGMENT = "pigment"
    private const val BALANCE = "hexcasting:media"
    private const val CAPACITY = "hexcasting:start_media"
    private const val DATA_VERSION = 3465

    fun hasProgram(stack: ItemStack) = original(stack)?.getList(PROGRAM)?.isPresent == true

    fun media(stack: ItemStack): Long? {
        if (stack.has(HexDataComponents.MEDIA.get()) || stack.has(HexDataComponents.HEX_HOLDER_PATTERNS.get())) return null
        return original(stack)?.getLong(BALANCE)?.orElse(null)?.coerceIn(0, maxOf(0L, legacyCapacity(stack)))
    }

    fun capacity(stack: ItemStack): Long? {
        if (stack.has(HexDataComponents.MEDIA_MAX.get()) || stack.has(HexDataComponents.HEX_HOLDER_PATTERNS.get())) return null
        return legacyCapacity(stack).takeIf { it >= 0 }
    }

    private fun legacyCapacity(stack: ItemStack) =
        stack.get(HexDataComponents.MEDIA_MAX.get()) ?: original(stack)?.getLongOr(CAPACITY, -1) ?: -1

    fun restore(stack: ItemStack, level: ServerLevel): List<Iota>? {
        val original = original(stack) ?: return null
        val raw = original.getList(PROGRAM).orElse(null) ?: return null
        val ops = RegistryOps.create(NbtOps.INSTANCE, level.registryAccess())
        val program = try {
            LegacyIotaReader(ops).read(raw)
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (IotaType.isTooLargeToSerialize(program)) return null

        capacity(stack)?.let { stack.set(HexDataComponents.MEDIA_MAX.get(), it) }
        media(stack)?.let { stack.set(HexDataComponents.MEDIA.get(), it) }
        if (!stack.has(HexDataComponents.PIGMENT.get())) {
            original.getCompound(PIGMENT).orElse(null)?.let { saved ->
                readPigment(saved, ops)?.let { stack.set(HexDataComponents.PIGMENT.get(), it) }
            }
        }
        stack.set(HexDataComponents.HEX_HOLDER_PATTERNS.get(), program)
        original.remove(PROGRAM)
        if (stack.has(HexDataComponents.MEDIA.get())) original.remove(BALANCE)
        if (stack.has(HexDataComponents.MEDIA_MAX.get())) original.remove(CAPACITY)
        if (stack.has(HexDataComponents.PIGMENT.get())) original.remove(PIGMENT)
        saveCustom(stack, original)
        return program
    }

    fun clear(stack: ItemStack) {
        val original = original(stack) ?: return
        if (!original.contains(PROGRAM) && !original.contains(PIGMENT)
            && !original.contains(BALANCE) && !original.contains(CAPACITY)
        ) return
        for (key in listOf(PROGRAM, PIGMENT, BALANCE, CAPACITY)) original.remove(key)
        saveCustom(stack, original)
    }

    private fun original(stack: ItemStack) = stack.get(DataComponents.CUSTOM_DATA)?.copyTag()

    private fun saveCustom(stack: ItemStack, original: CompoundTag) {
        if (original.isEmpty) stack.remove(DataComponents.CUSTOM_DATA)
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(original))
    }

    private fun readPigment(saved: CompoundTag, ops: RegistryOps<Tag>): FrozenPigment? {
        if (saved.isEmpty) return FrozenPigment.DEFAULT.get()
        val owner = saved.read("owner", UUIDUtil.CODEC).orElse(null) ?: return null
        val raw = saved.getCompound("stack").orElse(null) ?: return null
        val fixed = DataFixers.getDataFixer().update(
            References.ITEM_STACK, Dynamic<Tag>(NbtOps.INSTANCE, raw), DATA_VERSION,
            SharedConstants.getCurrentVersion().dataVersion().version()
        )
        val pigment = ItemStack.CODEC.parse(ops, fixed.value).result().orElse(null) ?: return null
        if (HexAPI.instance().findPigment(pigment, owner) == null) return null
        return FrozenPigment(pigment, owner)
    }
}
