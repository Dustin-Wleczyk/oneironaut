package net.beholderface.oneironaut.block

import net.beholderface.oneironaut.Oneironaut
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.redstone.Orientation
import ram.talia.hexal.HexalNative
import ram.talia.hexal.common.blocks.BlockSlipway
import ram.talia.hexal.common.blocks.entity.BlockEntitySlipway

class SlipwaySuppressorBlock(properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.POWERED, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(BlockStateProperties.POWERED)
    }

    override fun hasAnalogOutputSignal(state: BlockState) = true

    override fun getAnalogOutputSignal(state: BlockState, level: Level, pos: BlockPos, direction: Direction) =
        if (level.getBlockState(pos.above()).block is BlockSlipway) 15 else 0

    override fun isSignalSource(state: BlockState) = true

    override fun getStateForPlacement(context: BlockPlaceContext) =
        defaultBlockState().setValue(BlockStateProperties.POWERED, context.level.hasNeighborSignal(context.clickedPos))

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        if (level is ServerLevel && oldState.block !== this) updateSlipway(level, pos)
    }

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block,
                                 orientation: Orientation?, movedByPiston: Boolean) {
        if (level is ServerLevel) updateSlipway(level, pos)
    }

    private fun updateSlipway(level: ServerLevel, pos: BlockPos) {
        val state = level.getBlockState(pos)
        if (state.block !== this) return
        val powered = level.hasNeighborSignal(pos)
        if (state.getValue(BlockStateProperties.POWERED) != powered) {
            level.setBlock(pos, state.setValue(BlockStateProperties.POWERED, powered), UPDATE_CLIENTS)
        }
        val above = pos.above()
        val slipway = level.getBlockState(above).block
        when {
            powered && slipway is BlockSlipway -> level.setBlockAndUpdate(above, Oneironaut.INACTIVE_SLIPWAY.get().defaultBlockState())
            !powered && slipway is InactiveSlipwayBlock -> reactivateSlipway(level, above)
        }
        level.updateNeighbourForOutputSignal(pos, this)
    }

    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, movedByPiston: Boolean) {
        if (level.getBlockState(pos).block !== this && level.getBlockState(pos.above()).block is InactiveSlipwayBlock) {
            reactivateSlipway(level, pos.above())
        }
    }

    companion object {
        @JvmStatic
        fun reactivateSlipway(level: ServerLevel, pos: BlockPos) {
            level.setBlockAndUpdate(pos, HexalNative.SLIPWAY.get().defaultBlockState())
            val slipway = level.getBlockEntity(pos) as? BlockEntitySlipway ?: return
            slipway.suppressUntil(level.gameTime + 100L)
        }
    }
}
