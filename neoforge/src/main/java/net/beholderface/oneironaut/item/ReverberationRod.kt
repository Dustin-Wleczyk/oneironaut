package net.beholderface.oneironaut.item

import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.pigment.FrozenPigment
import at.petrak.hexcasting.common.items.magic.ItemPackagedHex
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds
import net.beholderface.oneironaut.casting.environments.ReverbRodCastEnv
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.stats.Stats
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemUseAnimation
import net.minecraft.world.level.Level
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.server.ServerStoppedEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.common.NeoForge
import java.util.IdentityHashMap

class ReverberationRod(properties: Properties) : ItemPackagedHex(properties) {
    override fun breakAfterDepletion() = false
    override fun cooldown() = 1
    override fun canDrawMediaFromInventory(stack: ItemStack) = false
    override fun getUseAnimation(stack: ItemStack) = ItemUseAnimation.NONE
    override fun getUseDuration(stack: ItemStack, user: LivingEntity) = MAX_USE_TICKS
    override fun hasHex(stack: ItemStack) = super.hasHex(stack) || LegacyRodData.hasProgram(stack)
    override fun getHex(stack: ItemStack, level: ServerLevel): List<Iota>? =
        super.getHex(stack, level) ?: LegacyRodData.restore(stack, level)
    override fun getMedia(stack: ItemStack) = LegacyRodData.media(stack) ?: super.getMedia(stack)
    override fun getMaxMedia(stack: ItemStack) = LegacyRodData.capacity(stack) ?: super.getMaxMedia(stack)

    override fun writeHex(stack: ItemStack, program: List<Iota>, pigment: FrozenPigment, media: Long) {
        super.writeHex(stack, program, pigment, media)
        LegacyRodData.clear(stack)
    }

    override fun clearHex(stack: ItemStack) {
        super.clearHex(stack)
        LegacyRodData.clear(stack)
    }

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        val stack = player.getItemInHand(hand)
        if (!hasHex(stack) || player.isUsingItem) return InteractionResult.FAIL
        if (level is ServerLevel && getHex(stack, level) == null) return InteractionResult.FAIL
        player.startUsingItem(hand)
        if (player is ServerPlayer && player.isUsingItem) {
            val env = ReverbRodCastEnv(player, hand)
            val session = Session(stack, env)
            sessions[player] = session
            player.awardStat(Stats.ITEM_USED.get(this))
            cast(player, session)
        }
        return InteractionResult.CONSUME
    }

    override fun onUseTick(level: Level, user: LivingEntity, stack: ItemStack, ticksRemaining: Int) {
        if (user !is ServerPlayer) return
        val session = active(user)
        if (session == null) {
            user.stopUsingItem()
            return
        }
        if (session.env.delay > 0) {
            session.env.delay--
        } else {
            cast(user, session)
        }
    }

    private fun cast(player: ServerPlayer, session: Session) {
        val env = session.env
        val code = getHex(session.stack, env.world)
        if (code == null) {
            player.stopUsingItem()
            end(player, session)
            return
        }

        env.resetSound()
        val result = CastingVM.empty(env).queueExecuteAndWrapIotas(code, env.world).resolutionType
        env.sound.sound()?.let { sound ->
            val now = env.world.gameTime
            val audible = now - session.lastSound >= 30 || env.sound == HexEvalSounds.MISHAP.get()
            if (audible) session.lastSound = now
            env.world.playSound(null, player.blockPosition(), if (audible) sound else SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 1f, 1f)
        }
        if (result == ResolvedPatternType.ERRORED || !env.running) {
            if (result == ResolvedPatternType.ERRORED) env.cooldown = 20
            player.stopUsingItem()
            end(player, session)
        }
    }

    private data class Session(val stack: ItemStack, val env: ReverbRodCastEnv, var lastSound: Long = -30)

    companion object {
        const val MAX_USE_TICKS = 20 * 60 * 60
        private val sessions = IdentityHashMap<ServerPlayer, Session>()

        private fun active(player: ServerPlayer): Session? {
            val session = sessions[player] ?: return null
            if (!player.isUsingItem || player.useItem !== session.stack ||
                player.getItemInHand(session.env.castingHand) !== session.stack || player.level() !== session.env.world) {
                end(player, session)
                return null
            }
            return session
        }

        private fun end(player: ServerPlayer, session: Session) {
            if (sessions.remove(player, session)) {
                session.env.running = false
                player.cooldowns.addCooldown(session.stack, session.env.cooldown)
            }
        }

        fun activeEnvironment(player: ServerPlayer) = active(player)?.env

        fun registerLifecycle() {
            NeoForge.EVENT_BUS.addListener { event: PlayerTickEvent.Post ->
                (event.entity as? ServerPlayer)?.let(::active)
            }
            NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerLoggedOutEvent -> sessions.remove(event.entity) }
            NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerChangedDimensionEvent -> sessions.remove(event.entity) }
            NeoForge.EVENT_BUS.addListener { event: ServerStoppedEvent ->
                sessions.keys.removeIf { it.level().server === event.server }
            }
        }
    }
}
