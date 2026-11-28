package net.beholderface.oneironaut.casting.detection

import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.eval.CastResult
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.OperationResult
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.eval.env.PlayerBasedCastEnv
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation
import at.petrak.hexcasting.api.casting.getEvaluatable
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.mishaps.MishapEvalTooMuch
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs
import at.petrak.hexcasting.api.casting.PatternShapeMatch
import at.petrak.hexcasting.api.pigment.FrozenPigment
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.common.lib.HexAttributes
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds
import at.petrak.hexcasting.forge.casting.CastingPlayerData
import net.beholderface.oneironaut.block.ExtradimensionalBoundary
import net.beholderface.oneironaut.casting.iotatypes.DimIota
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Predicate

object HeimdallsGambit : Action {
    private const val MAX_REMOTE_DEPTH = 16

    fun register(actions: DeferredRegister<ActionRegistryEntry>) {
        actions.register("extradimensionaleval") { ->
            ActionRegistryEntry(HexPattern.fromAngleString("wqwqwqwqwqwaqdeaqqe", HexDir.WEST), this)
        }
    }

    override fun operate(env: CastingEnvironment, image: CastingImage, continuation: SpellContinuation): OperationResult {
        val asRemote = env as? RemoteEnv
        val root = asRemote?.scope?.root ?: env
        if (root !is CircleCastEnv && root !is PlayerBasedCastEnv) throw MishapBadCaster()
        val depth = (asRemote?.scope?.depth ?: 0) + 1
        if (depth > MAX_REMOTE_DEPTH || image.opsConsumed >= env.maxOpCount()) throw MishapEvalTooMuch()
        if (image.stack.size < 2) throw MishapNotEnoughArgs(2, image.stack.size)
        val datum = image.stack[image.stack.size - 2]
        val destination = (datum as? DimIota)?.toWorld(env.world.server)
            ?: throw MishapInvalidIota.ofType(datum, 1, "oneironaut:imprint")
        if (destination == env.world) throw MishapInvalidIota.ofType(datum, 1, "oneironaut:differentimprint")
        val executable = image.stack.getEvaluatable(image.stack.lastIndex, image.stack.size)
        val instructions = executable.map({ listOf(it) }, { it.toList() })
        val cleared = ExtradimensionalBoundary.clearCorners(image).withUsedOp()
            .copy(stack = image.stack.init().init())
        // The VM discards this result during Prescience. Do not start the remote VM in that pass.
        if (image.simulateNext || instructions.isEmpty()) {
            return OperationResult(cleared, emptyList(), continuation, HexEvalSounds.HERMES.get())
        }
        val bounds = if (root is CircleCastEnv) ExtradimensionalBoundary.bounds(image, root.world, destination) else null
        val scope = RemoteScope(root, destination, bounds, depth)
        val remote = if (root is CircleCastEnv) RemoteCircle(scope, root) else RemotePlayer(scope)
        val vm = CastingVM(cleared, remote)
        val result = vm.queueExecuteAndWrapIotas(instructions, destination)
        if (!result.resolutionType.success) throw RemoteFailure()
        return OperationResult(vm.image, emptyList(), continuation, HexEvalSounds.HERMES.get())
    }

    private interface RemoteEnv {
        val scope: RemoteScope
    }

    private class RemoteScope(
        val root: CastingEnvironment, val destination: ServerLevel, val bounds: AABB?, val depth: Int,
    ) {
        val caster get() = root.castingEntity as? ServerPlayer

        fun isInRange(pos: Vec3): Boolean {
            if (bounds?.contains(pos) == true) return true
            val player = caster ?: return false
            val sentinel = CastingPlayerData.getSentinel(player) ?: return false
            if (!sentinel.extendsRange() || sentinel.dimension() != destination.dimension()) return false
            val radius = player.getAttributeValue(HexAttributes.SENTINEL_RADIUS)
            return pos.distanceToSqr(sentinel.position()) <= radius * radius + 1e-11
        }

        fun canEdit(pos: BlockPos): Boolean {
            val player = caster ?: return true
            return player.gameMode.gameModeForPlayer != GameType.ADVENTURE && destination.mayInteract(player, pos)
        }

        fun extract(cost: Long, simulate: Boolean): Long {
            var adjusted = cost
            repeat(depth) {
                if (adjusted > 0) {
                    adjusted = adjusted.coerceAtMost(Long.MAX_VALUE - adjusted / 4) + adjusted / 4
                }
            }
            return root.extractMedia(adjusted, simulate)
        }

        fun mishapPosition(): Vec3 {
            val scale = root.world.dimensionType().coordinateScale() / destination.dimensionType().coordinateScale()
            val origin = root.mishapSprayPos()
            return destination.worldBorder.clampVec3ToBound(origin.x * scale, origin.y, origin.z * scale)
        }
    }

    private class RemotePlayer(override val scope: RemoteScope) : CastingEnvironment(scope.destination), RemoteEnv {
        private val root get() = scope.root

        override fun precheckAction(match: PatternShapeMatch) = root.precheckAction(match)
        override fun isEnlightened() = root.isEnlightened
        override fun maxOpCount() = root.maxOpCount()
        override fun getCastingEntity() = root.castingEntity
        override fun getCastingHand() = root.castingHand
        override fun getMishapEnvironment() = root.mishapEnvironment
        override fun getUsableStacks(mode: StackDiscoveryMode) = root.getUsableStacks(mode)
        override fun getPrimaryStacks() = root.primaryStacks
        override fun replaceItem(predicate: Predicate<ItemStack>, replacement: ItemStack, hand: InteractionHand?) =
            root.replaceItem(predicate, replacement, hand)
        override fun getPigment() = root.pigment
        override fun setPigment(pigment: FrozenPigment?) = root.setPigment(pigment)
        override fun printMessage(message: Component) = root.printMessage(message)
        override fun postExecution(result: CastResult) = root.postExecution(result)
        override fun produceParticles(particles: ParticleSpray, color: FrozenPigment) =
            particles.sprayParticles(scope.destination, color)
        override fun mishapSprayPos() = scope.mishapPosition()
        override fun isVecInRangeEnvironment(vec: Vec3) = scope.isInRange(vec)
        override fun hasEditPermissionsAtEnvironment(pos: BlockPos) = scope.canEdit(pos)
        override fun extractMediaEnvironment(cost: Long, simulate: Boolean) = scope.extract(cost, simulate)
        override fun isCreativeMode() = scope.caster?.abilities?.instabuild == true
    }

    private class RemoteCircle(override val scope: RemoteScope, private val root: CircleCastEnv) :
        CircleCastEnv(scope.destination, root.circleState()), RemoteEnv {
        override fun precheckAction(match: PatternShapeMatch) = root.precheckAction(match)
        override fun isEnlightened() = root.isEnlightened
        override fun maxOpCount() = root.maxOpCount()
        override fun getCastingEntity() = root.castingEntity
        override fun getImpetus() = root.impetus
        override fun getMishapEnvironment() = root.mishapEnvironment
        override fun getUsableStacks(mode: StackDiscoveryMode) = root.getUsableStacks(mode)
        override fun getPrimaryStacks() = root.primaryStacks
        override fun replaceItem(predicate: Predicate<ItemStack>, replacement: ItemStack, hand: InteractionHand?) =
            root.replaceItem(predicate, replacement, hand)
        override fun getPigment() = root.pigment
        override fun setPigment(pigment: FrozenPigment?) = root.setPigment(pigment)
        override fun printMessage(message: Component) = root.printMessage(message)
        override fun postExecution(result: CastResult) = root.postExecution(result)
        override fun produceParticles(particles: ParticleSpray, color: FrozenPigment) =
            particles.sprayParticles(scope.destination, color)
        override fun mishapSprayPos() = scope.mishapPosition()
        override fun isVecInRangeEnvironment(vec: Vec3) = scope.isInRange(vec)
        override fun hasEditPermissionsAtEnvironment(pos: BlockPos) = scope.canEdit(pos)
        override fun extractMediaEnvironment(cost: Long, simulate: Boolean) = scope.extract(cost, simulate)
    }

    private class RemoteFailure : Mishap() {
        override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.RED)
        override fun particleSpray(env: CastingEnvironment) = ParticleSpray.burst(env.mishapSprayPos(), 1.0)
        override fun errorMessage(env: CastingEnvironment, errorCtx: Context): Component? = null
        override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>) = stack
    }
}
