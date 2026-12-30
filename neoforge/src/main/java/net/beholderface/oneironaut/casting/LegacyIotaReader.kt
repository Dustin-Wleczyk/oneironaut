package net.beholderface.oneironaut.casting

import at.petrak.hexcasting.api.casting.eval.vm.LegacyContinuationNbt
import at.petrak.hexcasting.api.casting.iota.BooleanIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import net.minecraft.nbt.ByteTag
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.LongArrayTag
import net.minecraft.nbt.Tag
import net.minecraft.resources.RegistryOps
import net.minecraft.world.phys.Vec3

internal class LegacyIotaReader(private val ops: RegistryOps<Tag>) {
    private var size = 0

    fun readDatum(datum: CompoundTag): Iota = read(ListTag().apply { add(datum) }).single()

    fun read(list: Tag, depth: Int = 0): List<Iota> {
        require(depth < IotaType.MAX_SERIALIZATION_DEPTH)
        return LegacyContinuationNbt.requireList(list, "original iota list").map { raw ->
            require(++size < IotaType.MAX_SERIALIZATION_TOTAL && raw is CompoundTag)
            val data = requireNotNull(raw.get("hexcasting:data"))
            when (raw.getStringOr("hexcasting:type", "")) {
                "hexcasting:pattern", "hexcasting:double" -> {
                    val old = ListTag().apply { add(raw) }
                    val encoded = LegacyContinuationNbt.iotas(old).first()
                    requireNotNull(IotaType.TYPED_CODEC.parse(ops, encoded).result().orElse(null))
                }
                "hexcasting:vec3" -> Vec3Iota(vector(data))
                "hexcasting:list" -> ListIota(read(data, depth + 1))
                "hexcasting:boolean" -> BooleanIota(requireNotNull((data as? ByteTag)?.asBoolean()?.orElse(null)))
                "hexcasting:null" -> NullIota()
                else -> throw IllegalArgumentException("Unsupported original iota")
            }
        }
    }

    private fun vector(data: Tag): Vec3 {
        val point = when (data) {
            is LongArrayTag -> {
                val values = data.asLongArray
                require(values.size == 3)
                Vec3(Double.fromBits(values[0]), Double.fromBits(values[1]), Double.fromBits(values[2]))
            }
            is CompoundTag -> Vec3(
                data.getDoubleOr("x", Double.NaN), data.getDoubleOr("y", Double.NaN), data.getDoubleOr("z", Double.NaN)
            )
            else -> throw IllegalArgumentException("Invalid original iota vector")
        }
        require(point.x.isFinite() && point.y.isFinite() && point.z.isFinite())
        return point
    }
}
