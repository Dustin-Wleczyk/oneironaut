package net.beholderface.oneironaut.casting.detection

import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getLivingEntityButNotArmorStand
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.misc.MediaConstants
import net.beholderface.oneironaut.Oneironaut
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister
import kotlin.math.abs

object UpliftingResonance : SpellAction {
    private const val DURATION = 1200
    private const val MAX_AMPLIFIER = 255
    private val effects = DeferredRegister.create(Registries.MOB_EFFECT, Oneironaut.MOD_ID)
    private val resonance = effects.register("not_missing", ::Resonance)

    override val argc = 1

    fun register(bus: IEventBus, actions: DeferredRegister<ActionRegistryEntry>) {
        effects.register(bus)
        actions.register("applynotmissing") { ->
            ActionRegistryEntry(HexPattern.fromAngleString("qdaeqeawaeqeadqqdeed", HexDir.SOUTH_WEST), this)
        }
    }

    @JvmStatic
    fun marked(entity: Entity): Boolean = entity is LivingEntity && entity.hasEffect(resonance)

    @JvmStatic
    fun extendsAmbit(env: CastingEnvironment, entity: Entity): Boolean =
        entity.level() === env.world && env.isVecInWorld(entity.position()) && marked(entity)

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val target = args.getLivingEntityButNotArmorStand(env.world, 0, argc)
        env.assertEntityInRange(target)
        val applications = (target.getEffect(resonance)?.amplifier ?: -1) + 1
        val amplifier = applications.coerceAtMost(MAX_AMPLIFIER)
        val cost = (applications + 1) * MediaConstants.SHARD_UNIT
        return SpellAction.Result(Mark(target, amplifier), cost,
            listOf(ParticleSpray.cloud(target.position().add(0.0, target.eyeHeight / 2.0, 0.0), 1.0)))
    }

    private data class Mark(val target: LivingEntity, val amplifier: Int) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (target.isAlive && target.level() === env.world) {
                target.addEffect(MobEffectInstance(resonance, DURATION, amplifier))
            }
        }
    }

    private class Resonance : MobEffect(MobEffectCategory.NEUTRAL, 0x7355ff) {
        override fun shouldApplyEffectTickThisTick(duration: Int, amplifier: Int) = true

        override fun applyEffectTick(world: ServerLevel, target: LivingEntity, amplifier: Int): Boolean {
            if (DetectionShielding.shrouded(target)) return true
            val random = world.random
            val dissonance = amplifier.coerceAtMost(5)
            val variation = (abs(random.nextGaussian() - 0.5) * 6 * dissonance).toInt().coerceAtMost(19)
            if (world.gameTime % (20 - variation) == 0L) {
                world.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, target.soundSource,
                    (2 + (random.nextGaussian() - 0.5) * dissonance / 3).toFloat(),
                    1 - random.nextFloat() * dissonance / 3)
            }
            return true
        }
    }
}
