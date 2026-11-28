package net.beholderface.oneironaut.casting.iotatypes

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import net.minecraft.core.registries.Registries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.function.BiFunction

class DimIota(private val dimension: Identifier) : Iota({ TYPE }) {
    constructor(dimension: String) : this(Identifier.parse(dimension))
    constructor(world: ServerLevel) : this(world.dimension())
    constructor(key: ResourceKey<Level>) : this(key.identifier())

    fun getDimString() = dimension.toString()
    fun getWorldKey(): ResourceKey<Level> = ResourceKey.create(Registries.DIMENSION, dimension)
    fun toWorld(server: MinecraftServer): ServerLevel? = server.getLevel(getWorldKey())

    override fun isTruthy(env: CastingEnvironment?) = true
    override fun toleratesOther(that: Iota) = that is DimIota && dimension == that.dimension
    override fun hashCode() = dimension.hashCode()

    override fun display(): Component {
        val identifier = getDimString()
        val color = when (identifier) {
            "minecraft:overworld" -> 0x00aa00
            "minecraft:the_nether" -> 0xaa0000
            "minecraft:the_end" -> 0xffff55
            "oneironaut:noosphere" -> 0xaa00aa
            "oneironaut:deep_noosphere" -> 0xb300de
            else -> 0x5555ff
        }
        val text = Component.literal(identifier).withColor(color)
        if (identifier == "oneironaut:noosphere" || identifier == "oneironaut:deep_noosphere") {
            text.withStyle { it.withBold(true) }
        }
        var transformed: Component = text
        for (transformer in transformers.values) transformed = transformer.transform(transformed, identifier)
        return if (transformed.string == identifier) transformed else Component.literal(identifier).withStyle(transformed.style)
    }

    class TextTransformer(@JvmField val uuid: UUID, private val function: BiFunction<Component, String, Component>) {
        fun transform(text: Component, worldKey: String): Component = function.apply(text, worldKey)

        companion object {
            @JvmStatic
            fun colorizer(key: String, color: Int) = TextTransformer(UUID.randomUUID()) { text, dimension ->
                if (dimension == key) text.copy().withColor(color) else text
            }
        }
    }

    companion object {
        const val DIM_KEY = "dim_key"
        private val transformers = ConcurrentHashMap<UUID, TextTransformer>()

        @JvmStatic fun registerTransformer(transformer: TextTransformer) { transformers[transformer.uuid] = transformer }
        @JvmStatic fun getTransformer(uuid: UUID): TextTransformer? = transformers[uuid]
        @JvmStatic fun removeTransformer(uuid: UUID) { transformers.remove(uuid) }

        @JvmField
        val TYPE = object : IotaType<DimIota>() {
            override fun color() = 0xff5555ff.toInt()
            override fun codec() = Identifier.CODEC.fieldOf(DIM_KEY).xmap(::DimIota, DimIota::dimension)
            override fun streamCodec(): StreamCodec<RegistryFriendlyByteBuf, DimIota> =
                Identifier.STREAM_CODEC.map(::DimIota, DimIota::dimension).cast()
        }
    }
}
