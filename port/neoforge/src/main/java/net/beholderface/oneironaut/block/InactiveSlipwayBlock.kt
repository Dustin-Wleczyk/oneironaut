package net.beholderface.oneironaut.block

import at.petrak.hexcasting.api.pigment.FrozenPigment
import at.petrak.hexcasting.common.lib.HexItems
import at.petrak.hexcasting.common.particles.ConjureParticleOptions
import net.minecraft.core.BlockPos
import net.minecraft.util.RandomSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import java.util.UUID

class InactiveSlipwayBlock(properties: Properties) : Block(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = Shapes.empty()

    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        val center = Vec3.atCenterOf(pos)
        repeat(HexItems.DYE_PIGMENTS.size) {
            val point = center.add(0.35 * random.nextGaussian(), 0.35 * random.nextGaussian(), 0.35 * random.nextGaussian())
            val item = HexItems.DYE_PIGMENTS.values.elementAt(random.nextInt(HexItems.DYE_PIGMENTS.size)).get()
            val pigment = FrozenPigment(ItemStack(item), UUID(0, 0))
            level.addParticle(ConjureParticleOptions(pigment.colorProvider.getColor(level.gameTime.toFloat(), point)),
                point.x, point.y, point.z, 0.0125 * random.nextDouble() - 0.5,
                0.0125 * random.nextDouble() - 0.5, 0.0125 * random.nextDouble() - 0.5)
        }
    }
}
