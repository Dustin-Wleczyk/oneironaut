package net.beholderface.oneironaut.casting

import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getLivingEntityButNotArmorStand
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.casting.mishaps.MishapBadEntity
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.forge.casting.BrainsweepData
import net.beholderface.oneironaut.Oneironaut
import net.beholderface.oneironaut.mixin.PsycheBrainAccess
import net.beholderface.oneironaut.mixin.PsycheMobAccess
import net.beholderface.oneironaut.network.RestorePsychePayload
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.animal.allay.Allay
import net.minecraft.world.entity.npc.villager.Villager
import net.minecraft.world.entity.npc.villager.VillagerProfession
import net.minecraft.world.item.trading.MerchantOffers
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.registries.DeferredRegister

object InstillPsyche : SpellAction {
    private val advancement = Oneironaut.id("unflay")
    override val argc = 1

    fun register(bus: IEventBus, actions: DeferredRegister<ActionRegistryEntry>) {
        bus.addListener(RestorePsychePayload::register)
        actions.register("reviveflayed") { ->
            ActionRegistryEntry(HexPattern.fromAngleString("qeqwqqedeeeeeaqwqeqaqedqde", HexDir.NORTH_EAST), this)
        }
    }

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val target = args.getLivingEntityButNotArmorStand(env.world, 0, argc)
        env.assertEntityInRange(target)
        if (target !is Mob || !target.isAlive || !BrainsweepData.isBrainswept(target)) {
            throw MishapBadEntity(target, Component.translatable("oneironaut.mishap.requiresflayedmob"))
        }
        val cost = if (target is Villager || target is Allay) 16 * MediaConstants.CRYSTAL_UNIT else 10 * MediaConstants.SHARD_UNIT
        return SpellAction.Result(Restore(target), cost, listOf(ParticleSpray.cloud(target.position(), 1.0)))
    }

    private data class Restore(val target: Mob) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val world = env.world
            if (!target.isAlive || target.level() !== world || !BrainsweepData.isBrainswept(target)) return
            target.persistentData.remove(BrainsweepData.TAG_BRAINSWEPT)
            target.isNoAi = false
            target.removeAllGoals { true }
            target.targetSelector.removeAllGoals { true }
            (target as PsycheMobAccess).oneironautRegisterGoals()
            if (target is Villager) {
                val brain = target.brain
                target.releasePoi(MemoryModuleType.JOB_SITE)
                target.releasePoi(MemoryModuleType.POTENTIAL_JOB_SITE)
                brain.eraseMemory(MemoryModuleType.JOB_SITE)
                brain.eraseMemory(MemoryModuleType.POTENTIAL_JOB_SITE)
                target.setTradingPlayer(null)
                target.villagerData = target.villagerData.withLevel(1).withProfession(world.registryAccess(), VillagerProfession.NITWIT)
                target.villagerXp = 0
                target.overrideOffers(MerchantOffers())
                target.refreshBrain(world)
                val caster = env.castingEntity as? ServerPlayer
                world.server.advancements.get(advancement)?.let { caster?.advancements?.award(it, "grant") }
            } else {
                val access = target as PsycheBrainAccess
                access.oneironautSetBrain(access.oneironautMakeBrain(target.brain.pack()))
            }
            PacketDistributor.sendToPlayersTrackingEntity(target, RestorePsychePayload(target.id))
        }
    }
}
