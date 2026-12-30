package net.beholderface.oneironaut.casting.idea

import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.beholderface.oneironaut.Oneironaut
import net.minecraft.core.UUIDUtil
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.EntityType
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType
import java.util.UUID

internal class IdeaLedger(initial: Map<String, Entry>) : SavedData() {
    private val entries = initial.toMutableMap()

    fun read(key: String, gameTime: Long): Entry? {
        val entry = entries[key] ?: return null
        if (!entry.expired(gameTime)) return entry
        entries.remove(key)
        setDirty()
        return null
    }

    fun correctExpired(gameTime: Long) {
        if (entries.values.removeIf { it.expired(gameTime) }) setDirty()
    }

    fun write(key: String, entry: Entry) {
        if ((entry.payload as? Payload.StoredIota)?.value is GarbageIota) {
            if (key == "everything") {
                entries.clear()
                setDirty()
            } else {
                erase(key)
            }
        } else {
            entries[key] = entry
            setDirty()
        }
    }

    fun erase(key: String) {
        if (entries.remove(key) != null) setDirty()
    }

    sealed interface Payload {
        data class StoredIota(val value: Iota) : Payload
        data class StoredEntity(val type: EntityType<*>, val tag: CompoundTag) : Payload {
            companion object {
                val CODEC: Codec<StoredEntity> = RecordCodecBuilder.create { builder ->
                    builder.group(
                        BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("entity_type").forGetter(StoredEntity::type),
                        CompoundTag.CODEC.fieldOf("entity").forGetter(StoredEntity::tag)
                    ).apply(builder, ::StoredEntity)
                }
            }
        }

        companion object {
            val CODEC: Codec<Payload> = Codec.either(StoredEntity.CODEC, IotaType.TYPED_CODEC).xmap(
                { it.map<Payload>({ entity -> entity }, { iota -> StoredIota(iota) }) },
                { payload ->
                    when (payload) {
                        is StoredIota -> Either.right(payload.value)
                        is StoredEntity -> Either.left(payload)
                    }
                }
            )
        }
    }

    data class Entry(val payload: Payload, val timestamp: Long, val writer: UUID, val writerName: Component) {
        fun expired(gameTime: Long) = gameTime - timestamp > Oneironaut.ideaLifetime().toLong()

        companion object {
            val CODEC: Codec<Entry> = RecordCodecBuilder.create { builder ->
                builder.group(
                    Payload.CODEC.fieldOf("entryData").forGetter(Entry::payload),
                    Codec.LONG.fieldOf("entryTimestamp").forGetter(Entry::timestamp),
                    UUIDUtil.CODEC.fieldOf("entryWriterID").forGetter(Entry::writer),
                    ComponentSerialization.CODEC.fieldOf("entryWriterName").forGetter(Entry::writerName)
                ).apply(builder, ::Entry)
            }
        }
    }

    companion object {
        private val CODEC = Codec.unboundedMap(Codec.STRING, Entry.CODEC).fieldOf("entries")
            .xmap(::IdeaLedger) { it.entries.toMap() }.codec()
        private val TYPE = SavedDataType(Oneironaut.id("idea_inscription"),
            { _: ServerLevel? -> IdeaLedger(emptyMap()) }, { _: ServerLevel? -> CODEC })

        fun get(level: ServerLevel): IdeaLedger {
            val overworld = level.server.overworld()
            val storage = overworld.dataStorage
            return storage.get(TYPE) ?: LegacyIdeaLedger.read(overworld)?.let { entries ->
                IdeaLedger(entries).also {
                    it.setDirty()
                    storage.set(TYPE, it)
                }
            } ?: storage.computeIfAbsent(TYPE)
        }
    }
}
