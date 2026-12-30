package net.beholderface.oneironaut.casting.patterns.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation
import at.petrak.hexcasting.api.misc.MediaConstants
import net.beholderface.oneironaut.Oneironaut
import net.beholderface.oneironaut.block.MediaCell
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3

internal object OpAdvanceAutomaton : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val first = args.getVec3(0, argc)
        val second = args.getVec3(1, argc)
        env.assertVecInRange(first)
        env.assertVecInRange(second)
        val a = BlockPos.containing(first)
        val b = BlockPos.containing(second)
        val lower = BlockPos(minOf(a.x, b.x), minOf(a.y, b.y), minOf(a.z, b.z))
        val upper = BlockPos(maxOf(a.x, b.x), maxOf(a.y, b.y), maxOf(a.z, b.z))
        for (x in listOf(lower.x, upper.x)) {
            for (y in listOf(lower.y, upper.y)) {
                for (z in listOf(lower.z, upper.z)) env.assertPosInRange(BlockPos(x, y, z))
            }
        }
        for (chunkX in ((lower.x - 1) shr 4)..((upper.x + 1) shr 4)) {
            for (chunkZ in ((lower.z - 1) shr 4)..((upper.z + 1) shr 4)) {
                if (!env.world.hasChunk(chunkX, chunkZ)) {
                    throw MishapBadLocation(Vec3(chunkX * 16.0, lower.y.toDouble(), chunkZ * 16.0), "out_of_world")
                }
            }
        }
        val cost = try {
            val area = Math.multiplyExact((upper.x - lower.x).toLong(), (upper.z - lower.z).toLong())
            Math.multiplyExact(Math.multiplyExact(area, (upper.y - lower.y).toLong()), MediaConstants.DUST_UNIT / 10)
        } catch (_: ArithmeticException) {
            throw MishapBadLocation(second, "out_of_world")
        }
        val cell = Oneironaut.CELL.get()
        val changes = mutableListOf<Change>()
        val neighbor = BlockPos.MutableBlockPos()
        for (y in lower.y..upper.y) for (z in lower.z..upper.z) for (x in lower.x..upper.x) {
            val at = BlockPos(x, y, z)
            val state = env.world.getBlockState(at)
            val alive = state.`is`(cell)
            if (!alive && !state.isAir) continue
            var count = 0
            for (dy in -1..1) for (dz in -1..1) for (dx in -1..1) {
                if ((dx != 0 || dy != 0 || dz != 0) &&
                    env.world.getBlockState(neighbor.set(x + dx, y + dy, z + dz)).`is`(cell)) count++
            }
            val result = when {
                alive && count !in 5..7 -> Blocks.AIR.defaultBlockState()
                alive || count == 6 -> cell.defaultBlockState()
                else -> continue
            }
            env.assertPosInRangeForEditing(at)
            changes.add(Change(at, state, result))
        }
        val center = Vec3.atCenterOf(lower).lerp(Vec3.atCenterOf(upper), 0.5)
        return SpellAction.Result(Generation(changes), cost, listOf(ParticleSpray.cloud(center, 2.0)))
    }

    private data class Change(val pos: BlockPos, val before: BlockState, val after: BlockState)

    private data class Generation(val changes: List<Change>) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (changes.any { !env.world.hasChunkAt(it.pos) || !env.hasEditPermissionsAt(it.pos) ||
                    env.world.getBlockState(it.pos) != it.before }) return
            for ((pos, before, after) in changes) {
                if (after != before) env.world.setBlockAndUpdate(pos, after)
                (env.world.getBlockEntity(pos) as? MediaCell.CellEntity)?.verify()
            }
        }
    }
}
