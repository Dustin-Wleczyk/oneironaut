package net.beholderface.oneironaut.casting.detection

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv
import at.petrak.hexcasting.api.casting.getLivingEntityButNotArmorStand
import at.petrak.hexcasting.api.casting.getPositiveDouble
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.common.lib.HexDamageTypes
import net.beholderface.oneironaut.Oneironaut
import net.beholderface.oneironaut.item.EndlessPhial
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.phys.AABB
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister
import kotlin.math.floor

object DetectionShielding {
    private val effects = DeferredRegister.create(Registries.MOB_EFFECT, Oneironaut.MOD_ID)
    private val resistance = effects.register("detection_resistance", ::Resistance)

    fun register(bus: IEventBus, actions: DeferredRegister<ActionRegistryEntry>) {
        effects.register(bus)
        actions.register("resistdetection") { ->
            ActionRegistryEntry(HexPattern.fromAngleString("wawwwdwdwwaqqqqqe", HexDir.EAST), Shield)
        }
        actions.register("detectshroud") { ->
            ActionRegistryEntry(HexPattern.fromAngleString("qqqqqwwaawewaawdww", HexDir.SOUTH_EAST), Discern)
        }
    }

    @JvmStatic
    fun shrouded(entity: Entity?) = entity is LivingEntity && entity.hasEffect(resistance)

    private object Shield : SpellAction {
        override val argc = 2

        override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
            val target = args.getLivingEntityButNotArmorStand(env.world, 0, argc)
            env.assertEntityInRange(target)
            val seconds = args.getPositiveDouble(1, argc)
            return SpellAction.Result(
                ShieldSpell(target, floor(seconds * 20).toInt()),
                (seconds * MediaConstants.DUST_UNIT * 2).toLong(),
                listOf(ParticleSpray.cloud(target.position(), 2.0)),
            )
        }
    }

    private class ShieldSpell(val target: LivingEntity, val duration: Int) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (duration > 0 && target.isAlive && target.level() == env.world) {
                target.addEffect(MobEffectInstance(resistance, duration), env.castingEntity)
            }
        }
    }

    private object Discern : ConstMediaAction {
        override val argc = 2
        override val mediaCost = MediaConstants.DUST_UNIT / 10

        override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
            val origin = args.getVec3(0, argc)
            env.assertVecInRange(origin)
            val radius = args.getPositiveDouble(1, argc)
            val bounds = AABB(origin, origin).inflate(radius)
            val directions = env.world.getEntities(null, bounds) {
                shrouded(it) && it.isAlive && env.isEntityInRange(it) && it.distanceToSqr(origin) <= radius * radius
            }.sortedBy { it.distanceToSqr(origin) }.map { it.position().subtract(origin).normalize() }.distinct()
            return listOf(ListIota(directions.map(::Vec3Iota)))
        }
    }

    private class Resistance : MobEffect(MobEffectCategory.BENEFICIAL, 0xcfa0f3) {
        override fun shouldApplyEffectTickThisTick(duration: Int, amplifier: Int) = true

        override fun applyEffectTick(world: ServerLevel, entity: LivingEntity, amplifier: Int): Boolean {
            val time = world.gameTime
            if (time % 5 == 0L) {
                world.playSound(null, entity.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, entity.soundSource, 1.5f, 1f)
            }
            if (amplifier >= 100 || time % 20 != 0L) return true
            if (entity is Mob && (HexAPI.instance().isBrainswept(entity)
                        || entity.mainHandItem.item is EndlessPhial || entity.offhandItem.item is EndlessPhial)) return true
            if (entity is ServerPlayer) {
                val env = object : StaffCastEnv(entity, InteractionHand.MAIN_HAND) {
                    override fun canOvercast() = true
                }
                if (env.extractMedia(MediaConstants.DUST_UNIT / 10, false) == 0L) return true
            }
            if (time % 40 == 0L) {
                Mishap.trulyHurt(entity, world.damageSources().source(HexDamageTypes.OVERCAST), 1f)
            }
            return true
        }
    }
}
