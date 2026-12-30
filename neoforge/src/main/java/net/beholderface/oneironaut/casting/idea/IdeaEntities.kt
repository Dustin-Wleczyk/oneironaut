package net.beholderface.oneironaut.casting.idea

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.casting.getEntity
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.EntityIota
import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadEntity
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.pigment.FrozenPigment
import at.petrak.hexcasting.common.lib.HexItems
import net.beholderface.oneironaut.Oneironaut
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.TagKey
import net.minecraft.util.ProblemReporter
import net.minecraft.util.Util
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntitySpawnRequest
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.storage.TagValueOutput
import net.minecraft.world.phys.Vec3
import ram.talia.hexal.common.entities.WanderingWisp

internal object IdeaEntities {
    const val DECORATIVE = "oneironaut:wisp_decorative"
    private val unstorable = TagKey.create(Registries.ENTITY_TYPE, Oneironaut.id("unstorable"))

    val inscribe: SpellAction = object : SpellAction {
        override val argc = 2

        override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
            val key = IdeaActions.key(args[0], env, 1)
            val entity = args.getEntity(env.world, 1, argc)
            env.assertEntityInRange(entity)
            if (entity.selfAndPassengers.anyMatch { it is Player || it.type.builtInRegistryHolder().`is`(unstorable) }) {
                throw MishapBadEntity(entity, Component.translatable("oneironaut.mishap.unstorable_entity"))
            }
            val cost = if (entity is LivingEntity) (MediaConstants.SHARD_UNIT * ((entity.maxHealth + entity.health) / 2)).toLong()
                else MediaConstants.CRYSTAL_UNIT
            return SpellAction.Result(Inscribe(entity, key), cost, listOf(ParticleSpray.burst(entity.position(), 2.0, 32)))
        }
    }

    private data class Inscribe(val entity: Entity, val key: String) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (entity.isRemoved) return
            val output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, env.world.registryAccess())
            if (!entity.saveAsPassenger(output)) return
            val ledger = IdeaLedger.get(env.world)
            val existing = ledger.read(key, env.world.gameTime)?.payload
            if (existing is IdeaLedger.Payload.StoredEntity && restore(existing, env.world, entity.position()) == null) return
            val snapshot = IdeaLedger.Payload.StoredEntity(entity.type, output.buildResult())
            ledger.write(key, IdeaActions.entry(env, snapshot))
            entity.passengersAndSelf.toList().forEach(Entity::discard)
        }
    }

    fun restore(entry: IdeaLedger.Payload.StoredEntity, level: ServerLevel, pos: Vec3): Entity? {
        val entity = EntityType.loadEntityRecursive(entry.tag, level, EntitySpawnRequest(EntitySpawnReason.LOAD, true)) { it }
            ?: return null
        entity.snapTo(pos)
        return entity.takeIf(level::tryAddFreshEntityWithPassengers)
    }

    val release: SpellAction = object : SpellAction {
        override val argc = 2
        override fun hasCastingSound(env: CastingEnvironment) = false
        override fun awardsCastingStat(env: CastingEnvironment) = false

        override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
            val position = args.getVec3(1, argc)
            env.assertVecInRange(position)
            return SpellAction.Result(Release(IdeaActions.key(args[0], env, 1), position), MediaConstants.CRYSTAL_UNIT, emptyList())
        }
    }

    private data class Release(val key: String, val pos: Vec3) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {}

        override fun cast(env: CastingEnvironment, image: CastingImage): CastingImage {
            val world = env.world
            val ledger = IdeaLedger.get(world)
            val payload = ledger.read(key, world.gameTime)?.payload
            val entity = when (payload) {
                is IdeaLedger.Payload.StoredEntity -> restore(payload, world, pos)?.also { ledger.erase(key) }
                is IdeaLedger.Payload.StoredIota -> decorative(world, pos, payload.value.type.color())
                null -> decorative(world, pos, null)
            }
            return image.copy(stack = image.stack.appended(entity?.let(::EntityIota) ?: GarbageIota()))
        }
    }

    private fun colorVector(color: Int) =
        Vec3((color shr 16 and 255) / 255.0, (color shr 8 and 255) / 255.0, (color and 255) / 255.0)

    private fun decorative(world: ServerLevel, pos: Vec3, color: Int?): WanderingWisp? {
        val wanted = color?.let(::colorVector)
        val dye = if (wanted == null) DyeColor.entries[world.random.nextInt(DyeColor.entries.size)] else
            DyeColor.entries.minBy { colorVector(it.textureDiffuseColor).distanceToSqr(wanted) }
        val wisp = WanderingWisp(world, pos)
        wisp.persistentData.putBoolean(DECORATIVE, true)
        wisp.setPigment(FrozenPigment(ItemStack(HexItems.DYE_PIGMENTS.getValue(dye).get()), Util.NIL_UUID))
        return wisp.takeIf(world::addFreshEntity)
    }
}
