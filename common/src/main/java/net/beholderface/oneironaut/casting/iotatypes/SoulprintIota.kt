package net.beholderface.oneironaut.casting.iotatypes

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.pigment.FrozenPigment
import at.petrak.hexcasting.api.HexAPI
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.beholderface.oneironaut.casting.idea.IdeaKeyable
import net.minecraft.core.UUIDUtil
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3
import java.util.UUID

class SoulprintIota(val entity: UUID, val entityName: String) : Iota({ TYPE }), IdeaKeyable {
    override fun isTruthy(env: CastingEnvironment?) = true
    override fun toleratesOther(that: Iota) = that is SoulprintIota && entity == that.entity
    override fun hashCode() = entity.hashCode()

    override fun display(): Component {
        val pigmentItem = BuiltInRegistries.ITEM.getOptional(HexAPI.modLoc("uuid_colorizer")).orElseThrow()
        val pigment = FrozenPigment(ItemStack(pigmentItem), entity)
        return Component.translatable("hexcasting.iota.oneironaut:uuid.label", entityName)
            .withColor(pigment.colorProvider.getColor(0f, Vec3.ZERO) and 0xffffff)
    }

    override fun getKey() = entity.toString() + "soul"
    override fun isValidKey(env: CastingEnvironment) = true

    companion object {
        @JvmField
        val TYPE = object : IotaType<SoulprintIota>() {
            override fun color() = 0xff7a63bc.toInt()
            override fun codec() = RecordCodecBuilder.mapCodec<SoulprintIota> { builder ->
                builder.group(
                    UUIDUtil.CODEC.fieldOf("iota_uuid").forGetter(SoulprintIota::entity),
                    Codec.STRING.fieldOf("entity_name").forGetter(SoulprintIota::entityName)
                ).apply(builder, ::SoulprintIota)
            }

            override fun streamCodec(): StreamCodec<RegistryFriendlyByteBuf, SoulprintIota> = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, SoulprintIota::entity,
                ByteBufCodecs.STRING_UTF8, SoulprintIota::entityName,
                ::SoulprintIota
            )
        }
    }
}
