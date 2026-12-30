package net.beholderface.oneironaut.casting.idea

import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.IotaType
import com.mojang.logging.LogUtils
import com.mojang.serialization.Dynamic
import net.beholderface.oneironaut.casting.LegacyIotaReader
import net.minecraft.SharedConstants
import net.minecraft.core.UUIDUtil
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtException
import net.minecraft.nbt.NbtIo
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.resources.Identifier
import net.minecraft.resources.RegistryOps
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.datafix.DataFixers
import net.minecraft.util.datafix.fixes.References
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.level.storage.LevelResource
import java.io.IOException
import java.nio.file.Files

internal object LegacyIdeaLedger {
    private const val FILE = "oneironaut_ideainscription.dat"
    private const val LEGACY_VERSION = 3465
    private val logger = LogUtils.getLogger()

    fun read(world: ServerLevel): Map<String, IdeaLedger.Entry>? {
        val root = world.server.getWorldPath(LevelResource.ROOT)
        val source = sequenceOf(root.resolve("data/$FILE"), root.resolve("dimensions/minecraft/overworld/data/$FILE"))
            .firstOrNull { Files.isRegularFile(it) } ?: return null
        val wrapper = try {
            NbtIo.readCompressed(source, NbtAccounter.create(64L * 1024 * 1024))
        } catch (failure: IOException) {
            logger.warn("Could not read original Idea ledger {}", source, failure)
            return null
        } catch (failure: NbtException) {
            logger.warn("Could not decode original Idea ledger {}", source, failure)
            return null
        }
        val data = wrapper.getCompound("data").orElse(null)
        if (data == null) {
            logger.warn("Original Idea ledger {} has no data compound", source)
            return null
        }
        val current = SharedConstants.getCurrentVersion().dataVersion().version()
        val version = wrapper.getIntOr("DataVersion", LEGACY_VERSION)
        if (version < 0 || version > current) {
            logger.warn("Original Idea ledger {} has unsupported data version {}", source, version)
            return null
        }
        val ops = RegistryOps.create(NbtOps.INSTANCE, world.registryAccess())
        val imported = mutableMapOf<String, IdeaLedger.Entry>()
        var unsupported = 0
        for (key in data.keySet()) {
            val row = data.getCompound(key).orElse(null)
            val entry = try {
                row?.let { decode(it, ops, version, current) }
            } catch (_: IllegalArgumentException) {
                null
            }
            if (entry == null) {
                unsupported++
            } else if (!entry.expired(world.gameTime)) {
                imported[key] = entry
            }
        }
        if (unsupported > 0) {
            logger.warn("Imported {} original Idea entries and left {} unsupported entries in {}", imported.size, unsupported, source)
        }
        return imported
    }

    private fun decode(row: CompoundTag, ops: RegistryOps<Tag>, version: Int, current: Int): IdeaLedger.Entry? {
        val type = row.getString("entryType").orElse(null)
        if (type == null) {
            val iota = row.getCompound("iota").orElse(null) ?: return null
            val value = readIota(iota, ops) ?: return null
            val timestamp = row.getLongOr("timestamp", -1)
            val writer = row.read("writer", UUIDUtil.CODEC).orElse(null) ?: return null
            return IdeaLedger.Entry(value, timestamp, writer, Component.literal("???")).takeIf { timestamp >= 0 }
        }
        val timestamp = row.getLongOr("entryTimestamp", -1)
        if (timestamp < 0) return null
        val writer = row.read("entryWriterID", UUIDUtil.CODEC).orElse(null) ?: return null
        val writerJson = row.getString("entryWriterName").orElse(null) ?: return null
        val writerText = DataFixers.getDataFixer().update(References.TEXT_COMPONENT,
            Dynamic<Tag>(NbtOps.INSTANCE, StringTag.valueOf(writerJson)), version, current).value
        val name = ComponentSerialization.CODEC.parse(ops, writerText).result().orElse(null) ?: return null
        val payload = row.getCompound("entryData").orElse(null) ?: return null
        val value = when (type) {
            "IOTA" -> payload.getCompound("iotaData").orElse(null)?.let { readIota(it, ops) }
            "ENTITY" -> readEntity(payload, version, current)
            else -> null
        } ?: return null
        return IdeaLedger.Entry(value, timestamp, writer, name)
    }

    private fun readIota(data: CompoundTag, ops: RegistryOps<Tag>): IdeaLedger.Payload.StoredIota? {
        val oldType = data.getString("hexcasting:type").orElse(null)
        val value = if (oldType == null || oldType == "hexcasting:continuation") {
            IotaType.TYPED_CODEC.parse(ops, data).result().orElse(null) ?: return null
        } else {
            LegacyIotaReader(ops).readDatum(data)
        }
        return if (value is GarbageIota || IotaType.isTooLargeToSerialize(listOf(value))) null
            else IdeaLedger.Payload.StoredIota(value)
    }

    private fun readEntity(data: CompoundTag, version: Int, current: Int): IdeaLedger.Payload.StoredEntity? {
        val originalType = Identifier.tryParse(data.getStringOr("entityType", "")) ?: return null
        val original = data.getCompound("entityData").orElse(null)?.copy() ?: return null
        original.putString("id", originalType.toString())
        val fixed = DataFixers.getDataFixer().update(References.ENTITY_TREE, Dynamic<Tag>(NbtOps.INSTANCE, original),
            version, current).value as? CompoundTag ?: return null
        val typeId = Identifier.tryParse(fixed.getStringOr("id", "")) ?: return null
        val type = BuiltInRegistries.ENTITY_TYPE.getOptional(typeId).orElse(null) ?: return null
        return if (type == EntityTypes.PLAYER) null else IdeaLedger.Payload.StoredEntity(type, fixed)
    }
}
