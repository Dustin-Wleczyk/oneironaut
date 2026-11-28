package net.beholderface.oneironaut.casting.patterns.spells.great

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.getEntity
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation
import at.petrak.hexcasting.api.casting.mishaps.MishapImmuneEntity
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.casting.mishaps.MishapLocationInWrongDimension
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.mod.HexConfig
import at.petrak.hexcasting.api.mod.HexTags
import at.petrak.hexcasting.api.player.FlightAbility
import at.petrak.hexcasting.common.blocks.BlockConjured
import at.petrak.hexcasting.common.lib.HexBlocks
import at.petrak.hexcasting.forge.casting.CastingPlayerData
import net.beholderface.oneironaut.Oneironaut
import net.beholderface.oneironaut.block.NoosphereGateway
import net.beholderface.oneironaut.casting.iotatypes.DimIota
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.FluidTags
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.portal.TeleportTransition
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

object OpDimTeleport : SpellAction {
    override val argc = 2

    private data class Departure(val dimension: ResourceKey<Level>, val tick: Long)
    private val departures = WeakHashMap<Entity, Departure>()

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val target = args.getEntity(env.world, 0, argc)
        env.assertEntityInRange(target)
        if (!Oneironaut.allowNonlivingShift() && (target !is LivingEntity || target is ArmorStand)) {
            throw MishapInvalidIota.ofType(args[0], 1, "entity.living")
        }
        if (!target.canUsePortal(false) || target.type.builtInRegistryHolder().`is`(HexTags.Entities.CANNOT_TELEPORT)) {
            throw MishapImmuneEntity(target)
        }
        if (target is ServerPlayer && target != env.castingEntity && !Oneironaut.allowOtherPlayerShift()
            && !(env is CircleCastEnv && env.circleState().bounds.aabb().contains(target.position()))) {
            throw MishapImmuneEntity(target)
        }

        val toSurface = args[1] is NullIota
        val destination = if (toSurface) env.world.server.getLevel(NoosphereGateway.NOOSPHERE)
        else (args[1] as? DimIota)?.toWorld(env.world.server)
        if (destination == null) throw MishapInvalidIota.ofType(args[1], 0, "oneironaut:imprint")
        if (!HexConfig.server().canTeleportInThisDimension(destination.dimension())) {
            throw MishapLocationInWrongDimension(destination.dimension().identifier())
        }

        val origin = env.world
        val returning = target == env.castingEntity &&
            departures[target] == Departure(destination.dimension(), origin.server.overworld().gameTime)
        val cost = when {
            origin == destination && !toSurface -> 0
            returning -> 5 * MediaConstants.DUST_UNIT
            else -> 20 * MediaConstants.CRYSTAL_UNIT
        }
        val particles = listOf(ParticleSpray.cloud(target.position(), 2.0))
        if (origin == destination) return SpellAction.Result(SameDimension(target), cost, particles)
        val scale = origin.dimensionType().coordinateScale() / destination.dimensionType().coordinateScale()
        val flying = (target as? ServerPlayer)?.abilities?.flying == true
        val landing = findLanding(destination, target, scale, flying)
            ?: throw MishapBadLocation(target.position(), "too_close_to_out")
        return SpellAction.Result(Travel(target, origin, destination, landing, scale, toSurface, flying), cost, particles)
    }

    private data class SameDimension(val target: Entity) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            (target as? ServerPlayer)?.sendSystemMessage(Component.translatable("hexcasting.spell.oneironaut:dimteleport.samedim"))
        }
    }

    private data class Landing(val position: Vec3, val footing: BlockPos?)

    private fun findLanding(level: ServerLevel, target: Entity, scale: Double, flying: Boolean): Landing? {
        val scaled = level.worldBorder.clampVec3ToBound(target.x * scale, target.y, target.z * scale)
        val original = BlockPos.containing(scaled)
        level.getChunkAt(original)
        val minY = level.minY + 1
        val maxY = level.maxY - maxOf(1, kotlin.math.ceil(target.bbHeight.toDouble()).toInt())
        val startY = original.y.coerceIn(minY + 4, maxY)
        var low = startY
        if (!flying) {
            while (low > minY && level.getBlockState(original.atY(low - 1)).getCollisionShape(level, original.atY(low - 1)).isEmpty
                && !hazard(level, original.atY(low - 1))) low--
            if (low == minY || hazard(level, original.atY(low - 1))) low = startY
        }
        for (y in low..maxY) {
            val feet = original.atY(y)
            if (hazard(level, feet) || hazard(level, feet.above())) continue
            val position = Vec3(scaled.x, y.toDouble(), scaled.z)
            if (level.noCollision(target, target.boundingBox.move(position.subtract(target.position())))) {
                val below = feet.below()
                return Landing(position, below.takeIf { !flying && level.getBlockState(it).isAir })
            }
        }
        return null
    }

    private fun hazard(level: ServerLevel, pos: BlockPos): Boolean {
        val state = level.getBlockState(pos)
        return state.fluidState.`is`(FluidTags.LAVA) || state.`is`(Blocks.FIRE) || state.`is`(Blocks.SOUL_FIRE)
            || state.`is`(Blocks.CAMPFIRE) || state.`is`(Blocks.SOUL_CAMPFIRE) || state.`is`(Blocks.MAGMA_BLOCK)
            || state.`is`(Blocks.CACTUS) || state.`is`(Blocks.SCULK_SHRIEKER)
    }

    private data class Travel(
        val target: Entity, val origin: ServerLevel, val destination: ServerLevel, val landing: Landing,
        val scale: Double, val toSurface: Boolean, val flying: Boolean,
    ) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (target.isRemoved || target.level() != origin
                || !HexConfig.server().canTeleportInThisDimension(destination.dimension())) return
            val player = target as? ServerPlayer
            val flight = player?.let(CastingPlayerData::getFlight)
            val moved = target.teleport(TeleportTransition(destination, landing.position, target.deltaMovement,
                target.yRot, target.xRot, TeleportTransition.PLACE_PORTAL_TICKET)) ?: return
            if (target == env.castingEntity) {
                departures[target] = Departure(origin.dimension(), origin.server.overworld().gameTime)
            }
            if (moved is ServerPlayer) {
                if (flight != null) {
                    CastingPlayerData.setFlight(moved, FlightAbility(flight.timeLeft(), destination.dimension(),
                        Vec3(flight.origin().x * scale, flight.origin().y, flight.origin().z * scale), flight.radius()))
                }
                moved.abilities.flying = flying
                moved.onUpdateAbilities()
                if (toSurface) {
                    moved.addEffect(MobEffectInstance(MobEffects.NAUSEA, 200))
                    moved.addEffect(MobEffectInstance(MobEffects.BLINDNESS, 100))
                }
            }
            if (!flying && moved is LivingEntity) moved.addEffect(MobEffectInstance(MobEffects.SLOW_FALLING, 1200))
            landing.footing?.let { pos ->
                if (destination.isEmptyBlock(pos) && ((moved as? ServerPlayer)?.let { destination.mayInteract(it, pos) } ?: true)) {
                    destination.setBlockAndUpdate(pos, HexBlocks.CONJURED_BLOCK.get().defaultBlockState())
                    BlockConjured.setColor(destination, pos, env.pigment)
                }
            }
        }
    }
}
