package net.beholderface.oneironaut.casting.patterns.spells.great

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.block.circle.BlockAbstractImpetus
import at.petrak.hexcasting.api.block.circle.BlockCircleComponent
import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.mod.HexConfig
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.forge.casting.SpellPermissions
import net.beholderface.oneironaut.Oneironaut
import net.beholderface.oneironaut.block.NoosphereGateway
import net.beholderface.oneironaut.casting.iotatypes.DimIota
import net.beholderface.oneironaut.item.RiftResidueItem
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.ProblemReporter
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.DyeColor
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.portal.TeleportTransition
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.ln

object OpSwapSpace : SpellAction {
    override val argc = 3
    private const val MAX_VOLUME = 512_000L
    private const val MAX_EDGE = 385
    private val quietUpdate = Block.UPDATE_CLIENTS or Block.UPDATE_KNOWN_SHAPE or Block.UPDATE_SUPPRESS_DROPS or
        Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS or Block.UPDATE_SKIP_ON_PLACE

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val source = env.world
        val target = (args[2] as? DimIota)?.toWorld(source.server)
            ?: throw MishapInvalidIota.ofType(args[2], 0, "oneironaut:imprint")
        val from = region(args, 0)
        val to = region(args, 1)
        assertDestination(source, from)
        assertDestination(target, to)
        if (from.size != to.size) throw BadSwap("oneironaut:badcuboid.mismatch")
        if (maxOf(from.size.x, from.size.y, from.size.z) > MAX_EDGE) throw BadSwap("oneironaut:badcuboid.toobig")
        val volume = from.size.x.toLong() * from.size.y * from.size.z
        if (volume > MAX_VOLUME) throw BadSwap("oneironaut:badcuboid.toobig")
        for (corner in from.corners()) env.assertVecInRange(Vec3.atLowerCornerOf(corner))
        if (Oneironaut.requireNoosphereForSwap() && !isNoosphere(source) && !isNoosphere(target)) {
            throw BadSwap("oneironaut:nonoosphere")
        }
        if (source == target && from.bounds.intersects(to.bounds)) throw BadSwap("oneironaut:badcuboid.overlap")
        var dust = if (volume <= 1001) ln(volume.toDouble()) / ln(1.036) + 5 else volume / 5.0
        val move = env.castingEntity?.let { entity ->
            when {
                entity.level() === source && from.bounds.contains(entity.position()) ->
                    MoveCaster(entity, source, from, target, to)
                entity.level() === target && to.bounds.contains(entity.position()) ->
                    MoveCaster(entity, target, to, source, from)
                else -> null
            }
        }
        if (move != null) dust += 250
        return SpellAction.Result(Swap(source, from, target, to, move), (dust * MediaConstants.DUST_UNIT).toLong(),
            listOf(ParticleSpray.cloud(env.mishapSprayPos(), 2.0)))
    }

    private fun region(args: List<Iota>, index: Int): Region {
        val values = args.getList(index, argc)
        if (values.size != 2) {
            throw MishapInvalidIota(args[index], argc - 1 - index,
                Component.translatable("oneironaut.mishap.wrongsizelist"))
        }
        val points = values.map { (it as? Vec3Iota)?.vec3 }
        if (points.any { it == null || !it.x.isFinite() || !it.y.isFinite() || !it.z.isFinite() }) {
            throw MishapInvalidIota(args[index], argc - 1 - index,
                Component.translatable("oneironaut.mishap.twovectorsplease"))
        }
        val first = BlockPos.containing(points.first()!!)
        val second = BlockPos.containing(points.last()!!)
        return Region(BlockPos.min(first, second), BlockPos.max(first, second))
    }

    private fun assertDestination(world: ServerLevel, region: Region) {
        if (!HexConfig.server().canTeleportInThisDimension(world.dimension())) {
            throw MishapBadLocation(Vec3.ZERO, "bad_dimension")
        }
        for (corner in region.corners()) {
            if (!world.isInWorldBounds(corner) || !world.worldBorder.isWithinBounds(corner)) {
                throw MishapBadLocation(Vec3.atLowerCornerOf(corner), "out_of_world")
            }
        }
    }

    private fun isNoosphere(world: ServerLevel): Boolean =
        world.dimension() == NoosphereGateway.NOOSPHERE || world.dimension() == RiftResidueItem.DEEP_NOOSPHERE

    private data class Region(val min: BlockPos, val max: BlockPos) {
        val size = max.subtract(min).offset(1, 1, 1)
        val bounds = AABB.encapsulatingFullBlocks(min, max)

        fun corners(): List<BlockPos> = listOf(min.x, max.x).flatMap { x ->
            listOf(min.y, max.y).flatMap { y -> listOf(min.z, max.z).map { z -> BlockPos(x, y, z) } }
        }.distinct()
    }

    private data class MoveCaster(
        val entity: LivingEntity, val before: ServerLevel, val from: Region, val after: ServerLevel, val to: Region,
    ) {
        fun apply() {
            if (entity.level() !== before || !entity.isAlive || !from.bounds.contains(entity.position())) return
            val position = Vec3.atLowerCornerOf(to.min).add(entity.position().subtract(Vec3.atLowerCornerOf(from.min)))
            entity.teleport(TeleportTransition(after, position, entity.deltaMovement,
                entity.yRot, entity.xRot, TeleportTransition.PLACE_PORTAL_TICKET))
        }
    }

    private data class Swap(val source: ServerLevel, val from: Region, val target: ServerLevel, val to: Region, val move: MoveCaster?) :
        RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val player = env.castingEntity as? ServerPlayer
            val swapsBlockEntities = Oneironaut.canSwapBlockEntities()
            val changed = ArrayList<Pair<BlockPos, BlockPos>>()
            for (point in BlockPos.betweenClosed(from.min, from.max)) {
                val first = point.immutable()
                val second = to.min.offset(point.subtract(from.min))
                val before = source.getBlockState(first)
                val after = target.getBlockState(second)
                if (!swapsBlockEntities && (before.hasBlockEntity() || after.hasBlockEntity())) continue
                if (!allowed(source, first, before, player) || !allowed(target, second, after, player)) continue
                if (before == after && !before.hasBlockEntity()) continue
                val outgoing = Cell.capture(source, first, before) ?: continue
                val incoming = Cell.capture(target, second, after) ?: continue
                if (exchange(source, first, outgoing, target, second, incoming)) changed.add(first to second)
            }
            for ((first, second) in changed) {
                notifyNeighbors(source, first)
                notifyNeighbors(target, second)
            }
            move?.apply()
        }

        private fun allowed(world: ServerLevel, pos: BlockPos, state: BlockState, player: ServerPlayer?): Boolean =
            state.getDestroySpeed(world, pos) >= 0 &&
                (player == null || (player.gameMode.gameModeForPlayer != GameType.ADVENTURE && world.mayInteract(player, pos))) &&
                SpellPermissions.isBreakingAllowed(world, pos, state, player)
    }

    private data class Cell(val state: BlockState, val data: CompoundTag?) {
        fun moved(): Cell {
            if (!state.hasProperty(BlockCircleComponent.ENERGIZED)) return this
            val inactive = state.setValue(BlockCircleComponent.ENERGIZED, false)
            if (state.block !is BlockAbstractImpetus || data == null) return Cell(inactive, data)
            val payload = data.copy()
            payload.remove(BlockEntityAbstractImpetus.TAG_EXECUTION_STATE)
            payload.remove(BlockEntityAbstractImpetus.TAG_ERROR_DISPLAY)
            payload.remove(BlockEntityAbstractImpetus.TAG_ERROR_MSG)
            return Cell(inactive, payload)
        }

        fun write(world: ServerLevel, pos: BlockPos): Boolean {
            if (world.getBlockEntity(pos) != null) {
                if (!world.setBlock(pos, Blocks.VOID_AIR.defaultBlockState(), quietUpdate)) return false
            }
            if (!world.setBlock(pos, state, quietUpdate) && world.getBlockState(pos) != state) return false
            if (data != null) {
                val entity = world.getBlockEntity(pos) ?: return false
                entity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), data))
                entity.setChanged()
                world.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS)
            }
            return true
        }

        companion object {
            fun capture(world: ServerLevel, pos: BlockPos, state: BlockState): Cell? {
                if (!state.hasBlockEntity()) return Cell(state, null)
                return world.getBlockEntity(pos)?.let { Cell(state, it.saveWithoutMetadata(world.registryAccess())) }
            }
        }
    }

    private fun exchange(source: ServerLevel, first: BlockPos, outgoing: Cell,
                         target: ServerLevel, second: BlockPos, incoming: Cell): Boolean {
        try {
            if (incoming.moved().write(source, first) && outgoing.moved().write(target, second)) return true
        } catch (failure: RuntimeException) {
            HexAPI.LOGGER.warn("Spatial Interchange could not move cells at {} and {}", first, second, failure)
        }
        val restoredSource = outgoing.write(source, first)
        val restoredTarget = incoming.write(target, second)
        check(restoredSource && restoredTarget) { "Spatial Interchange could not restore cells at $first and $second" }
        return false
    }

    private fun notifyNeighbors(world: ServerLevel, pos: BlockPos) {
        val state = world.getBlockState(pos)
        state.updateNeighbourShapes(world, pos, Block.UPDATE_ALL)
        world.updateNeighborsAt(pos, state.block)
        world.updateNeighbourForOutputSignal(pos, state.block)
    }

    private class BadSwap(val key: String) : Mishap() {
        override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.PURPLE)
        override fun particleSpray(env: CastingEnvironment) = ParticleSpray.burst(env.mishapSprayPos(), 1.0)
        override fun errorMessage(env: CastingEnvironment, errorCtx: Context) = error(key)
        override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>): TreeList<Iota> {
            val pos = env.mishapSprayPos()
            env.world.explode(null, pos.x, pos.y, pos.z, .25f, Level.ExplosionInteraction.NONE)
            return stack.appended(GarbageIota())
        }
    }
}
